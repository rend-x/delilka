import secrets
from uuid import uuid4

from argon2 import PasswordHasher
from argon2.exceptions import VerifyMismatchError
from argon2.low_level import Type
from fastapi import APIRouter, Request

from .core import DB, ApiError, Op, bearer_hash, hash_token, signed, unauthorized
from .models import Login, Refresh, Register

router = APIRouter(prefix="/auth")
hasher = PasswordHasher(type=Type.ID, memory_cost=19456, time_cost=2, parallelism=1)
dummy_hash = hasher.hash(secrets.token_urlsafe(32))
ACCESS_TTL = 900
REFRESH_TTL = 2592000


def issue(db, user_id, sid, access, refresh):
    db.execute(
        """INSERT INTO sessions
           (id, user_id, access_hash, refresh_hash, access_expires_at, refresh_expires_at)
           VALUES (%s, %s, %s, %s, clock_timestamp() + %s * interval '1 second',
                   clock_timestamp() + %s * interval '1 second')""",
        (sid, user_id, hash_token(access), hash_token(refresh), ACCESS_TTL, REFRESH_TTL),
    )


def result(db, user_id, sid, access, refresh):
    user = db.execute("SELECT id, name, phone, created_at FROM users WHERE id=%s", (user_id,)).fetchone()
    user["initials"] = "".join(word[0].upper() for word in user["name"].split()[:2])
    user["phone_verified"] = False
    return dict(
        user=user,
        session_id=sid,
        access_token=access,
        token_type="Bearer",
        expires_in=ACCESS_TTL,
        refresh_token=refresh,
        refresh_expires_in=REFRESH_TTL,
    )


def first_tokens(key, sid):
    # Reproduce a lost registration response without persisting bearer credentials.
    return signed(key, "registration-access", str(sid)), signed(key, "registration-refresh", str(sid))


@router.post("/register", status_code=201)
def register(body: Register, request: Request, db: DB, op: Op):
    key = request.app.state.key

    def create():
        row = db.execute(
            """INSERT INTO users (name, phone, password_hash) VALUES (%s, %s, %s)
               ON CONFLICT (phone) DO NOTHING RETURNING id""",
            (body.name, body.phone, hasher.hash(body.password)),
        ).fetchone()
        if not row:
            raise ApiError(409, "PHONE_TAKEN", "Этот номер уже зарегистрирован.", "phone")
        sid = uuid4()
        issue(db, row["id"], sid, *first_tokens(key, sid))
        return {"session_id": sid}

    # Never include the password in a fast fingerprint. Verify it via Argon2 on replay.
    sid = op.run("registration", body.model_dump(exclude={"password"}), create)["session_id"]
    if op.replayed and not verify_credentials(body, db):
        return ApiError(409, "KEY_CONFLICT", "Ключ уже использован для другого запроса.").response()
    access, refresh = first_tokens(key, sid)
    session = db.execute(
        """SELECT user_id FROM sessions WHERE id=%s AND refresh_hash=%s
           AND refresh_expires_at > clock_timestamp() FOR SHARE""",
        (sid, hash_token(refresh)),
    ).fetchone()
    if not session:
        raise ApiError(409, "REGISTRATION_COMPLETED", "Аккаунт уже создан. Войдите заново.")
    return result(db, session["user_id"], sid, access, refresh)


def verify_credentials(body: Login, db):
    # Concurrent attempts for the same number serialize on the same row.
    bucket = hash_token(body.phone)
    attempts = db.execute(
        """INSERT INTO login_attempts VALUES (%s, 1, now() + interval '5 minutes')
           ON CONFLICT (bucket) DO UPDATE SET
             failures=CASE WHEN login_attempts.expires_at <= now() THEN 1 ELSE login_attempts.failures+1 END,
             expires_at=CASE WHEN login_attempts.expires_at <= now() THEN excluded.expires_at
                             ELSE login_attempts.expires_at END
           RETURNING failures""",
        (bucket,),
    ).fetchone()
    if attempts["failures"] > 5:
        raise ApiError(429, "RATE_LIMITED", "Слишком много попыток. Попробуйте позже.")
    user = db.execute("SELECT id, password_hash FROM users WHERE phone=%s", (body.phone,)).fetchone()
    try:
        valid = hasher.verify(user["password_hash"] if user else dummy_hash, body.password)
    except VerifyMismatchError:
        valid = False
    if not valid or not user:
        return None
    db.execute("DELETE FROM login_attempts WHERE bucket=%s", (bucket,))
    return user["id"]


@router.post("/login")
def login(body: Login, db: DB):
    user_id = verify_credentials(body, db)
    if not user_id:
        # Return a response rather than rolling back the failed-attempt counter.
        return ApiError(401, "INVALID_CREDENTIALS", "Неверный телефон или пароль").response()
    sid, access, refresh = uuid4(), secrets.token_urlsafe(32), secrets.token_urlsafe(32)
    issue(db, user_id, sid, access, refresh)
    return result(db, user_id, sid, access, refresh)


@router.post("/refresh")
def rotate(body: Refresh, db: DB):
    access, refresh = secrets.token_urlsafe(32), secrets.token_urlsafe(32)
    row = db.execute(
        """UPDATE sessions SET access_hash=%s, refresh_hash=%s,
                  access_expires_at=clock_timestamp() + %s * interval '1 second',
                  refresh_expires_at=clock_timestamp() + %s * interval '1 second'
           WHERE refresh_hash=%s AND refresh_expires_at > clock_timestamp()
           RETURNING id, user_id""",
        (
            hash_token(access),
            hash_token(refresh),
            ACCESS_TTL,
            REFRESH_TTL,
            hash_token(body.refresh_token),
        ),
    ).fetchone()
    if not row:
        raise unauthorized()
    return result(db, row["user_id"], row["id"], access, refresh)


@router.post("/logout", status_code=204)
def logout(request: Request, db: DB):
    deleted = db.execute(
        "DELETE FROM sessions WHERE access_hash=%s AND access_expires_at > clock_timestamp()",
        (bearer_hash(request),),
    )
    if not deleted.rowcount:
        raise unauthorized()
