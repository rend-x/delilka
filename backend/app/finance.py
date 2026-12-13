from uuid import UUID

from fastapi import APIRouter

from .core import DB, ApiError, Group, Op, forbidden, invalid, missing
from .models import Decision, ExpenseData, Repayment

router = APIRouter(prefix="/groups/{groupId}")


def read_expenses(db, gid):
    # Aggregate the two lists separately so a purchase with N payers and M shares
    # never duplicates amounts through an N x M join.
    rows = db.execute(
        """SELECT e.id, e.group_id, e.created_by, e.created_at, e.updated_at, e.deleted_at,
           jsonb_build_object(
             'title', e.title, 'amount_minor', e.amount_minor, 'currency', 'RUB',
             'split_mode', e.split_mode,
             'contributions', (SELECT jsonb_agg(jsonb_build_object(
                 'member_id', c.member_id, 'amount_minor', c.amount_minor) ORDER BY c.position)
                 FROM contributions c WHERE c.expense_id=e.id),
             'shares', (SELECT jsonb_agg(jsonb_strip_nulls(jsonb_build_object(
                 'member_id', s.member_id, 'amount_minor', s.amount_minor, 'weight', s.weight))
                 ORDER BY s.position) FROM shares s WHERE s.expense_id=e.id)
           ) AS data
           FROM expenses e WHERE e.group_id=%s AND e.deleted_at IS NULL
           ORDER BY e.created_at, e.id""",
        (gid,),
    )
    return rows.fetchall()


def group_members(db, gid, ids):
    rows = db.execute(
        "SELECT id, user_id FROM members WHERE group_id=%s AND id=ANY(%s)", (gid, list(ids))
    ).fetchall()
    if len(rows) != len(ids):
        raise invalid("member_id", "Все участники должны принадлежать этой группе.")
    return {row["id"]: row for row in rows}


def own_expense(db, group, eid):
    row = db.execute(
        "SELECT created_by, deleted_at FROM expenses WHERE group_id=%s AND id=%s", (group.id, eid)
    ).fetchone()
    if not row:
        raise missing()
    if row["created_by"] != group.user_id:
        raise forbidden()
    return row


def save_expense(body, group, db, op, eid=None):
    existing = own_expense(db, group, eid) if eid else None
    ids = {x.member_id for x in [*body.contributions, *body.shares]}
    members = group_members(db, group.id, ids)
    if not group.owner and any(members[c.member_id]["user_id"] is None for c in body.contributions):
        raise forbidden()

    def save():
        fields = (body.title, body.amount_minor, body.split_mode)
        if existing:
            if existing["deleted_at"]:
                raise missing()
            row = db.execute(
                """UPDATE expenses SET title=%s, amount_minor=%s, split_mode=%s, updated_at=clock_timestamp()
                   WHERE group_id=%s AND id=%s
                   RETURNING id, group_id, created_by, created_at, updated_at, deleted_at""",
                (*fields, group.id, eid),
            ).fetchone()
            db.execute("DELETE FROM contributions WHERE expense_id=%s", (eid,))
            db.execute("DELETE FROM shares WHERE expense_id=%s", (eid,))
        else:
            row = db.execute(
                """INSERT INTO expenses (title, amount_minor, split_mode, group_id, created_by)
                   VALUES (%s, %s, %s, %s, %s)
                   RETURNING id, group_id, created_by, created_at, updated_at, deleted_at""",
                (*fields, group.id, group.user_id),
            ).fetchone()

        with db.cursor() as cur:
            cur.executemany(
                """INSERT INTO contributions (group_id, expense_id, member_id, amount_minor, position)
                   VALUES (%s, %s, %s, %s, %s)""",
                [
                    (group.id, row["id"], x.member_id, x.amount_minor, i)
                    for i, x in enumerate(body.contributions)
                ],
            )
            cur.executemany(
                """INSERT INTO shares (group_id, expense_id, member_id, amount_minor, weight, position)
                   VALUES (%s, %s, %s, %s, %s, %s)""",
                [
                    (group.id, row["id"], x.member_id, x.amount_minor, x.weight, i)
                    for i, x in enumerate(body.shares)
                ],
            )
        group.bump(db)
        row["data"] = body.model_dump(exclude_none=True)
        return row

    return op.run(group.user_id, body, save, group)


@router.post("/expenses", status_code=201)
def create_expense(body: ExpenseData, group: Group, db: DB, op: Op):
    return save_expense(body, group, db, op)


@router.put("/expenses/{expenseId}")
def replace_expense(expenseId: UUID, body: ExpenseData, group: Group, db: DB, op: Op):
    return save_expense(body, group, db, op, expenseId)


@router.delete("/expenses/{expenseId}", status_code=204)
def delete_expense(expenseId: UUID, group: Group, db: DB, op: Op):
    row = own_expense(db, group, expenseId)

    def remove():
        if row["deleted_at"]:
            raise missing()
        db.execute(
            """UPDATE expenses SET deleted_at=clock_timestamp(), updated_at=clock_timestamp()
                      WHERE group_id=%s AND id=%s""",
            (group.id, expenseId),
        )
        group.bump(db)

    return op.run(group.user_id, None, remove, group)


@router.post("/repayments", status_code=201)
def create_repayment(body: Repayment, group: Group, db: DB, op: Op):
    members = group_members(db, group.id, {body.sender_member_id, body.recipient_member_id})
    if not group.represents(members[body.sender_member_id]):
        raise forbidden()

    def create():
        row = db.execute(
            """INSERT INTO repayments
               (group_id, sender_member_id, recipient_member_id, amount_minor, created_by)
               VALUES (%s, %s, %s, %s, %s) RETURNING *""",
            (
                group.id,
                body.sender_member_id,
                body.recipient_member_id,
                body.amount_minor,
                group.user_id,
            ),
        ).fetchone()
        group.bump(db)
        return row

    return op.run(group.user_id, body, create, group)


@router.put("/repayments/{repaymentId}/decision")
def decide(repaymentId: UUID, body: Decision, group: Group, db: DB, op: Op):
    row = db.execute(
        "SELECT * FROM repayments WHERE group_id=%s AND id=%s", (group.id, repaymentId)
    ).fetchone()
    if not row:
        raise missing()
    recipient = row["recipient_member_id"]
    if not group.represents(group_members(db, group.id, {recipient})[recipient]):
        raise forbidden()

    def update():
        status = "confirmed" if body.decision == "confirm" else "rejected"
        if row["status"] == status:
            return row
        if row["status"] != "pending":
            raise ApiError(409, "ALREADY_DECIDED", "По возврату уже принято другое решение.")
        updated = db.execute(
            """UPDATE repayments SET status=%s, decided_by=%s, decided_at=clock_timestamp()
               WHERE group_id=%s AND id=%s AND status='pending' RETURNING *""",
            (status, group.user_id, group.id, repaymentId),
        ).fetchone()
        group.bump(db)
        return updated

    return op.run(group.user_id, body, update, group)
