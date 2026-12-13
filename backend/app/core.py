import base64
import hashlib
import hmac
import json
import os
import re
import secrets
from collections.abc import Callable, Iterator
from contextlib import asynccontextmanager
from dataclasses import dataclass
from pathlib import Path
from typing import Annotated
from uuid import UUID, uuid4

from fastapi import Depends, Header, Request, Response
from fastapi.encoders import jsonable_encoder
from fastapi.responses import JSONResponse
from psycopg import Connection
from psycopg.rows import dict_row
from psycopg.types.json import Jsonb
from psycopg_pool import ConnectionPool


class ApiError(Exception):
    def __init__(self, status: int, code: str, message: str, field: str | None = None):
        self.status = status
        self.content = dict(code=code, message=message, field=field, request_id=str(uuid4()))

    def response(self):
        return JSONResponse(self.content, status_code=self.status, headers={"Cache-Control": "no-store"})


def forbidden():
    return ApiError(403, "FORBIDDEN", "Недостаточно прав.")


def missing():
    return ApiError(404, "NOT_FOUND", "Запись не найдена.")


def invalid(field, message):
    return ApiError(422, "VALIDATION_ERROR", message, field)


def unauthorized():
    return ApiError(401, "UNAUTHORIZED", "Требуется действующая сессия.")


def hash_token(token: str) -> bytes:
    return hashlib.sha256(token.encode()).digest()


def signed(key: bytes, purpose: str, value: str) -> str:
    mac = hmac.digest(key, f"{purpose}:{value}".encode(), "sha256")
    return base64.urlsafe_b64encode(mac).decode().rstrip("=")


def load_key() -> bytes:
    if key := os.getenv("APP_SECRET"):
        value = key.encode()
    else:
        path = Path(os.environ["SECRET_FILE"])
        if not path.exists():
            with os.fdopen(os.open(path, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600), "wb") as file:
                file.write(secrets.token_bytes(32))
        value = path.read_bytes()
    if len(value) < 32:
        raise RuntimeError("Server key must have at least 32 bytes")
    return value


@asynccontextmanager
async def lifespan(app):
    app.state.key = load_key()
    with ConnectionPool(
        os.getenv("DATABASE_URL", ""),
        min_size=1,
        max_size=12,
        timeout=10,
        kwargs={"row_factory": dict_row, "options": "-c timezone=UTC"},
    ) as pool:
        with pool.connection() as conn:
            conn.execute("SELECT pg_advisory_xact_lock(88971191)")
            conn.execute("CREATE TABLE IF NOT EXISTS schema_versions (version integer PRIMARY KEY)")
            if not conn.execute("SELECT 1 FROM schema_versions WHERE version=1").fetchone():
                conn.execute(Path(__file__).with_name("schema.sql").read_text())
                conn.execute("INSERT INTO schema_versions VALUES (1)")
        app.state.pool = pool
        yield


def connection(request: Request) -> Iterator[Connection]:
    with request.app.state.pool.connection() as conn:
        yield conn


# A request shares one transaction. Commit (including deferred FK checks) before sending the response.
DB = Annotated[Connection, Depends(connection, scope="function")]


def bearer_hash(request: Request) -> bytes:
    scheme, _, token = request.headers.get("authorization", "").partition(" ")
    if scheme.lower() != "bearer" or not token:
        raise unauthorized()
    return hash_token(token)


def current_session(request: Request, db: DB):
    session = db.execute(
        """SELECT s.id, s.user_id, u.name FROM sessions s JOIN users u ON u.id=s.user_id
           WHERE s.access_hash=%s AND s.access_expires_at > clock_timestamp()
           FOR SHARE OF s""",
        (bearer_hash(request),),
    ).fetchone()
    if not session:
        raise unauthorized()
    return session


Session = Annotated[dict, Depends(current_session, scope="function")]


@dataclass
class GroupAccess:
    group: dict
    member_id: UUID
    user_id: UUID

    @property
    def id(self):
        return self.group["id"]

    @property
    def owner(self):
        return self.member_id == self.group["owner_member_id"]

    def represents(self, member: dict) -> bool:
        return member["id"] == self.member_id or (self.owner and member["user_id"] is None)

    def bump(self, db: Connection):
        self.group["revision"] = bump_revision(db, self.id)


def bump_revision(db, group_id):
    return db.execute(
        "UPDATE groups SET revision=revision+1 WHERE id=%s RETURNING revision", (group_id,)
    ).fetchone()["revision"]


def group_access(groupId: UUID, request: Request, db: DB, session: Session):
    # All writers take the same lock, so the snapshot stays consistent across multiple queries.
    lock = "FOR SHARE OF g" if request.method == "GET" else "FOR UPDATE OF g"
    row = db.execute(
        """SELECT g.*, m.id AS member_id FROM groups g JOIN members m ON m.group_id=g.id
           WHERE g.id=%s AND m.user_id=%s """
        + lock,
        (groupId, session["user_id"]),
    ).fetchone()
    if not row:
        raise missing()
    member_id = row.pop("member_id")
    return GroupAccess(row, member_id, session["user_id"])


Group = Annotated[GroupAccess, Depends(group_access, scope="function")]


class Operation:
    """Serialize a user's key across endpoints and replay successes before checking If-Match."""

    def __init__(
        self,
        request: Request,
        response: Response,
        db: DB,
        key: Annotated[UUID, Header(alias="Idempotency-Key")],
    ):
        self.request, self.response, self.db, self.key = request, response, db, key
        self.replayed = False

    def run(self, scope: UUID | str, body, action: Callable, group: GroupAccess | None = None):
        match = self.request.headers.get("if-match")
        scope = str(scope)
        payload = [self.request.method, self.request.url.path, body, match]
        fingerprint = hmac.digest(
            self.request.app.state.key,
            json.dumps(jsonable_encoder(payload), sort_keys=True).encode(),
            "sha256",
        )
        self.db.execute(
            "SELECT pg_advisory_xact_lock(hashtextextended(%s, 0))", (scope + str(self.key),)
        )
        saved = self.db.execute(
            "SELECT * FROM operations WHERE scope=%s AND key=%s", (scope, self.key)
        ).fetchone()
        if saved:
            if not hmac.compare_digest(saved["fingerprint"], fingerprint):
                raise ApiError(409, "KEY_CONFLICT", "Ключ уже использован для другого запроса.")
            self.replayed = True
            result, revision = saved["result"], saved["revision"]
        else:
            if group:
                if match is None:
                    raise ApiError(428, "REVISION_REQUIRED", "Укажите If-Match.")
                if not re.fullmatch(r'"[0-9]+"', match):
                    raise ApiError(400, "BAD_REQUEST", "Неверный формат If-Match.")
                if match != f'"{group.group["revision"]}"':
                    raise ApiError(412, "REVISION_CONFLICT", "Загрузите группу заново.")
            result = jsonable_encoder(action())
            revision = group.group["revision"] if group else None
            self.db.execute(
                """INSERT INTO operations (scope, key, fingerprint, result, revision)
                   VALUES (%s, %s, %s, %s, %s)""",
                (scope, self.key, fingerprint, Jsonb(result), revision),
            )
        if revision is not None:
            self.response.headers["ETag"] = f'"{revision}"'
        return result


Op = Annotated[Operation, Depends(Operation, scope="function")]
