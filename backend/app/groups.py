import hmac
import os
from typing import Annotated
from uuid import UUID, uuid4

from fastapi import APIRouter, Query, Request, Response

from .core import DB, ApiError, Group, Op, Session, bump_revision, forbidden, hash_token, missing, signed
from .finance import read_expenses
from .models import NewGroup, NewMember

router = APIRouter()


def member_result(member, owner_id):
    return {**member, "state": "active", "role": "owner" if member["id"] == owner_id else "member"}


@router.get("/groups")
def list_groups(
    request: Request,
    db: DB,
    session: Session,
    q: str = "",
    limit: Annotated[int, Query(ge=1, le=100)] = 20,
    cursor: str | None = None,
):
    uid = session["user_id"]
    q = q.strip()
    if "\x00" in q:
        raise ApiError(400, "BAD_REQUEST", "Неверная строка поиска.", "q")

    def page_token(gid):
        return f"{gid}." + signed(request.app.state.key, "page", f"{uid}:{q}:{gid}")

    sql = """SELECT g.* FROM groups g JOIN members m ON m.group_id=g.id
             WHERE m.user_id=%s AND strpos(lower(g.name), lower(%s)) > 0"""
    params = [uid, q]
    if cursor is not None:
        try:
            last = UUID(cursor.partition(".")[0])
            if not hmac.compare_digest(cursor.encode(), page_token(last).encode()):
                raise ValueError
        except ValueError:
            raise ApiError(400, "BAD_CURSOR", "Неверный курсор.", "cursor") from None
        sql += " AND (g.created_at, g.id) < (SELECT created_at, id FROM groups WHERE id=%s)"
        params.append(last)
    sql += " ORDER BY g.created_at DESC, g.id DESC LIMIT %s"
    rows = db.execute(sql, [*params, limit + 1]).fetchall()
    return {
        "items": rows[:limit],
        "next_cursor": page_token(rows[limit - 1]["id"]) if len(rows) > limit else None,
    }


@router.post("/groups", status_code=201)
def create_group(body: NewGroup, db: DB, session: Session, op: Op):
    def create():
        mid = uuid4()
        group = db.execute(
            "INSERT INTO groups (name, owner_member_id) VALUES (%s, %s) RETURNING *", (body.name, mid)
        ).fetchone()
        db.execute(
            "INSERT INTO members (id, group_id, user_id, name) VALUES (%s, %s, %s, %s)",
            (mid, group["id"], session["user_id"], session["name"]),
        )
        return group

    return op.run(session["user_id"], body, create)


@router.get("/groups/{groupId}/snapshot")
def snapshot(group: Group, db: DB, response: Response):
    members = db.execute(
        "SELECT id, user_id, name, joined_at FROM members WHERE group_id=%s ORDER BY joined_at,id",
        (group.id,),
    ).fetchall()
    repayments = db.execute(
        "SELECT * FROM repayments WHERE group_id=%s ORDER BY created_at,id", (group.id,)
    ).fetchall()
    response.headers["ETag"] = f'"{group.group["revision"]}"'
    return dict(
        group=group.group,
        calculation_version=1,
        members=[member_result(m, group.group["owner_member_id"]) for m in members],
        expenses=read_expenses(db, group.id),
        repayments=repayments,
    )


@router.post("/groups/{groupId}/members", status_code=201)
def add_member(body: NewMember, group: Group, db: DB, op: Op):
    if not group.owner:
        raise forbidden()

    def create():
        row = db.execute(
            """INSERT INTO members (group_id, name) VALUES (%s, %s)
               RETURNING id, user_id, name, joined_at""",
            (group.id, body.name),
        ).fetchone()
        group.bump(db)
        return member_result(row, group.group["owner_member_id"])

    return op.run(group.user_id, body, create, group)


@router.post("/groups/{groupId}/invitations", status_code=201)
def invite(request: Request, group: Group, db: DB, op: Op):
    if not group.owner:
        raise forbidden()

    def create():
        iid = uuid4()
        code = signed(request.app.state.key, "invite", str(iid))
        return db.execute(
            """INSERT INTO invitations (id, group_id, code_hash) VALUES (%s, %s, %s)
               RETURNING id, expires_at""",
            (iid, group.id, hash_token(code)),
        ).fetchone()

    result = op.run(group.user_id, None, create)
    code = signed(request.app.state.key, "invite", result["id"])
    base = os.getenv("INVITE_BASE_URL", "http://127.0.0.1:8000/api/v1/invitations")
    return dict(code=code, url=f"{base.rstrip('/')}/{code}", expires_at=result["expires_at"])


def invitation(db, code, lock=False):
    row = db.execute(
        """SELECT i.group_id, g.name AS group_name, i.expires_at FROM invitations i
           JOIN groups g ON i.group_id=g.id WHERE i.code_hash=%s"""
        + (" FOR UPDATE OF g" if lock else ""),
        (hash_token(code),),
    ).fetchone()
    if not row:
        raise missing()
    if db.execute("SELECT clock_timestamp() >= %s AS expired", (row["expires_at"],)).fetchone()[
        "expired"
    ]:
        raise ApiError(410, "INVITATION_EXPIRED", "Срок приглашения истёк.")
    return row


@router.get("/invitations/{invitationCode}")
def preview(invitationCode: str, db: DB, session: Session):
    return {**invitation(db, invitationCode), "kind": "join"}


@router.post("/invitations/{invitationCode}/accept")
def accept(invitationCode: str, db: DB, session: Session, op: Op):
    gid = invitation(db, invitationCode, lock=True)["group_id"]
    uid = session["user_id"]

    def join():
        member = db.execute(
            "SELECT id FROM members WHERE group_id=%s AND user_id=%s", (gid, uid)
        ).fetchone()
        if not member:
            member = db.execute(
                "INSERT INTO members (group_id, user_id, name) VALUES (%s, %s, %s) RETURNING id",
                (gid, uid, session["name"]),
            ).fetchone()
            bump_revision(db, gid)
        return dict(group_id=gid, status="joined", member_id=member["id"])

    return op.run(uid, None, join)
