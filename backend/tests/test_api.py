import json
import os
import re
import secrets
from concurrent.futures import ThreadPoolExecutor
from uuid import uuid4

import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient
from jsonschema import Draft7Validator, FormatChecker

from app.core import ApiError, GroupAccess
from app.main import CONTRACT, PREFIX, app


def as_json_schema(obj):
    if isinstance(obj, dict):
        schema = {k: as_json_schema(v) for k, v in obj.items() if k != "example"}
        if schema.pop("nullable", False):
            return {"anyOf": [schema, {"type": "null"}]}
        return schema
    if isinstance(obj, list):
        return [as_json_schema(v) for v in obj]
    return obj


contract = json.loads(CONTRACT.read_text())
components = as_json_schema(contract["components"])


@pytest.fixture(scope="module")
def client():
    if not os.getenv("DATABASE_URL", "").endswith("/delilka_test"):
        pytest.fail("Use a separate delilka_test database")
    os.environ["APP_SECRET"] = secrets.token_hex(32)
    with TestClient(app) as c:
        yield c


def call(client, method, path, auth=None, body=None, rev=None, key=None, expected=200, **kwargs):
    headers = {}
    if auth:
        headers["Authorization"] = "Bearer " + auth["access_token"]
    route = next(p for p in contract["paths"] if re.fullmatch(re.sub(r"\{\w+\}", "[^/]+", p), path))
    spec = contract["paths"][route][method.lower()]
    if (
        any(p.get("$ref", "").endswith("IdempotencyKey") for p in spec.get("parameters", []))
        and key is not False
    ):
        headers["Idempotency-Key"] = str(key or uuid4())
    if rev is not None:
        headers["If-Match"] = f'"{rev}"'
    response = client.request(method, PREFIX + path, headers=headers, json=body, **kwargs)
    assert response.status_code == expected, (method, route, response.status_code)
    assert response.headers["cache-control"] == "no-store"
    if expected >= 400:
        schema = {"$ref": "#/components/schemas/ApiError"}
    else:
        meta = spec["responses"][str(expected)]
        if "ETag" in meta.get("headers", {}):
            assert re.fullmatch('"[0-9]+"', response.headers["etag"])
        if expected == 204:
            assert response.content == b""
            return response
        schema = meta["content"]["application/json"]["schema"]
    Draft7Validator({"components": components, **schema}, format_checker=FormatChecker()).validate(
        response.json()
    )
    return response


def credentials(name):
    return {
        "name": name,
        "phone": f"+79{secrets.randbelow(10**9):09d}",
        "password": secrets.token_hex(12),
    }


def user(c, name="Аня"):
    return call(c, "post", "/auth/register", body=credentials(name), expected=201).json()


def group(c, owner, name="Сочи"):
    return call(c, "post", "/groups", owner, {"name": name}, expected=201).json()


def snap(c, account, path):
    response = call(c, "get", path + "/snapshot", account)
    assert response.headers["etag"] == f'"{response.json()["group"]["revision"]}"'
    return response.json()


def test_contract(client):
    expected = {
        (PREFIX + path, method) for path, methods in contract["paths"].items() for method in methods
    }
    routes = FastAPI.openapi(app)["paths"]
    assert {(path, method) for path, methods in routes.items() for method in methods} == expected
    assert len(expected) == 16
    assert client.get("/openapi.json").json()["paths"] == contract["paths"]
    assert client.get("/health").json() == {"status": "ok"}


def test_sessions_and_registration(client):
    body, key = credentials("Аня"), uuid4()

    def register(status):
        return call(client, "post", "/auth/register", body=body, key=key, expected=status).json()

    account = register(201)
    assert account == register(201)
    assert account["expires_in"] == 900 and account["refresh_expires_in"] == 2592000
    call(client, "post", "/auth/register", body=body, expected=409)
    call(
        client, "post", "/auth/register", body={**body, "password": "other-pass"}, key=key, expected=409
    )
    login = {"phone": "8" + body["phone"][2:], "password": body["password"]}
    other = call(client, "post", "/auth/login", body=login).json()
    assert other["user"] == account["user"]
    data = {"refresh_token": account["refresh_token"]}
    fresh = call(client, "post", "/auth/refresh", body=data).json()
    assert (
        fresh["session_id"] == account["session_id"] and fresh["refresh_token"] != data["refresh_token"]
    )
    call(client, "get", "/groups", account, expected=401)
    call(client, "post", "/auth/refresh", body=data, expected=401)
    assert register(409)["code"] == "REGISTRATION_COMPLETED"
    call(client, "post", "/auth/logout", fresh, expected=204)
    call(client, "post", "/auth/logout", fresh, expected=401)
    call(client, "post", "/auth/refresh", body={"refresh_token": fresh["refresh_token"]}, expected=401)
    call(client, "get", "/groups", other)


def test_validation_and_throttle(client):
    body = credentials("Аня")
    call(client, "post", "/auth/register", body=body, key=False, expected=400)
    call(client, "post", "/auth/register", body={**body, "password": "abc"}, expected=422)
    call(client, "post", "/auth/register", body={**body, "phone": "bad"}, expected=422)
    call(client, "post", "/auth/register", body=body, expected=201)
    wrong = {"phone": body["phone"], "password": "bad"}
    for i in range(5):
        call(client, "post", "/auth/login", body=wrong, expected=401)
    call(client, "post", "/auth/login", body=wrong, expected=429)
    call(client, "get", "/groups", expected=401)


def test_invitation_and_access(client):
    a, b = user(client), user(client, "Боря")
    g = group(client, a)
    path = "/groups/" + g["id"]
    call(client, "get", path + "/snapshot", b, expected=404)
    assert not call(client, "get", "/groups", b).json()["items"]
    key = uuid4()
    invite = call(client, "post", path + "/invitations", a, key=key, expected=201).json()
    assert invite == call(client, "post", path + "/invitations", a, key=key, expected=201).json()
    link = "/invitations/" + invite["code"]
    call(client, "get", link, expected=401)
    call(client, "get", link, b)
    call(client, "get", path + "/snapshot", b, expected=404)
    joined = call(client, "post", link + "/accept", b).json()
    assert call(client, "post", link + "/accept", b).json() == joined
    data = snap(client, b, path)
    assert len(data["members"]) == 2 and data["group"]["revision"] == 2
    call(client, "post", path + "/invitations", b, expected=403)
    call(client, "post", path + "/members", b, {"name": "Вера"}, 2, expected=403)
    with app.state.pool.connection() as db:
        db.execute(
            "UPDATE invitations SET expires_at=now()-interval '1 minute' WHERE group_id=%s", (g["id"],)
        )
    call(client, "get", link, b, expected=410)
    call(client, "post", link + "/accept", b, expected=410)


def test_search(client):
    a = user(client)
    first, last = group(client, a), group(client, a, "Сочи 2")
    group(client, a, "Москва")
    page = call(client, "get", "/groups", a, params={"q": "соч", "limit": 1}).json()
    assert page["items"] == [last]
    cursor = page["next_cursor"]
    assert call(client, "get", "/groups", a, params={"q": "соч", "cursor": cursor}).json()["items"] == [
        first
    ]
    call(client, "get", "/groups", a, params={"cursor": cursor}, expected=400)
    call(client, "get", "/groups", a, params={"limit": 101}, expected=400)


def setup_group(c):
    a, b = user(c), user(c, "Боря")
    g = group(c, a)
    path = "/groups/" + g["id"]
    invite = call(c, "post", path + "/invitations", a, expected=201).json()
    member = call(c, "post", "/invitations/" + invite["code"] + "/accept", b).json()
    guest = call(c, "post", path + "/members", a, {"name": "Вера"}, 2, expected=201).json()
    assert guest["user_id"] is None
    return a, b, path, g["owner_member_id"], member["member_id"], guest["id"]


def expense(payer, other):
    return {
        "title": "Обед",
        "amount_minor": 1000,
        "split_mode": "weights",
        "contributions": [
            {"member_id": payer, "amount_minor": 700},
            {"member_id": other, "amount_minor": 300},
        ],
        "shares": [
            {"member_id": payer, "amount_minor": 400, "weight": "2.00"},
            {"member_id": other, "amount_minor": 600, "weight": "3"},
        ],
    }


def test_expense_lifecycle(client):
    a, b, path, alice, bob, guest = setup_group(client)
    expenses = path + "/expenses"
    data = expense(alice, bob)
    key = uuid4()
    created = call(client, "post", expenses, b, data, 3, key, 201)
    assert created.headers["etag"] == '"4"'
    assert created.json()["created_by"] == b["user"]["id"]
    assert call(client, "post", expenses, b, data, 3, key, 201).json() == created.json()
    call(client, "post", expenses, b, {**data, "title": "Новое"}, 3, key, 409)
    call(client, "post", expenses, b, data, 3, expected=412)
    assert snap(client, a, path)["expenses"] == [created.json()]
    item = expenses + "/" + created.json()["id"]
    call(client, "put", item, a, data, 4, expected=403)
    call(client, "delete", item, a, rev=4, expected=403)
    replaced = {
        **data,
        "title": "Ужин",
        "split_mode": "amounts",
        "contributions": [{"member_id": bob, "amount_minor": 1000}],
        "shares": [{"member_id": guest, "amount_minor": 1000}, {"member_id": bob, "amount_minor": 0}],
    }
    updated = call(client, "put", item, b, replaced, 4).json()
    assert updated["id"] == created.json()["id"]
    assert snap(client, b, path)["expenses"] == [updated]
    deletion = uuid4()
    for _ in range(2):
        deleted = call(client, "delete", item, b, rev=5, key=deletion, expected=204)
        assert deleted.headers["etag"] == '"6"'
    assert snap(client, b, path)["expenses"] == []
    call(client, "put", item, b, data, 6, expected=404)


def test_integrity(client):
    a, b, path, alice, bob, guest = setup_group(client)
    url = path + "/expenses"
    data = expense(alice, bob)
    foreign = group(client, a)["owner_member_id"]
    call(client, "post", url, a, data, expected=428)
    call(client, "post", url, b, expense(alice, guest), 3, expected=403)
    for patch in [
        {"contributions": [{"member_id": alice, "amount_minor": 999}]},
        {"shares": [{"member_id": alice, "amount_minor": 900, "weight": "1"}]},
        {"shares": [{"member_id": alice, "amount_minor": 1000}]},
        {"shares": [{"member_id": alice, "amount_minor": 1000, "weight": "0.00"}]},
        {"currency": "USD"},
        {"amount_minor": 1000.0},
        {"title": " "},
        {"created_by": b["user"]["id"]},
        expense(alice, alice),
        expense(alice, foreign),
    ]:
        call(client, "post", url, a, {**data, **patch}, 3, expected=422)
    assert snap(client, a, path)["group"]["revision"] == 3
    assert not snap(client, b, path)["expenses"]


def payment(sender, recipient):
    return {"sender_member_id": sender, "recipient_member_id": recipient, "amount_minor": 200}


def test_repayment_lifecycle(client):
    a, b, path, alice, bob, guest = setup_group(client)
    url = path + "/repayments"
    e = call(client, "post", path + "/expenses", a, expense(alice, bob), 3, expected=201).json()
    call(client, "post", url, a, payment(bob, alice), 4, expected=403)
    call(client, "post", url, a, payment(alice, alice), 4, expected=422)
    call(client, "post", url, b, payment(guest, alice), 4, expected=403)
    pending = call(client, "post", url, b, payment(bob, alice), 4, expected=201).json()
    assert pending["status"] == "pending" and pending["decided_by"] is None
    target = url + "/" + pending["id"] + "/decision"
    yes = {"decision": "confirm"}
    call(client, "put", target, b, yes, 5, expected=403)
    key = uuid4()
    done = call(client, "put", target, a, yes, 5, key).json()
    assert done["status"] == "confirmed" and done["decided_by"] == a["user"]["id"]
    assert call(client, "put", target, a, yes, 5, key).json() == done
    assert call(client, "put", target, a, yes, 6).json() == done
    call(client, "put", target, a, {"decision": "reject"}, 6, expected=409)
    call(client, "delete", path + "/expenses/" + e["id"], a, rev=6, expected=204)
    assert snap(client, b, path)["repayments"] == [done]


def test_guest_actions(client):
    a, b, path, alice, bob, guest = setup_group(client)
    url = path + "/repayments"
    call(client, "post", path + "/expenses", a, expense(alice, guest), 3, expected=201)
    pending = call(client, "post", url, a, payment(guest, bob), 4, expected=201).json()
    assert pending["created_by"] == a["user"]["id"]
    target = url + "/" + pending["id"] + "/decision"
    no = {"decision": "reject"}
    call(client, "put", target, a, no, 5, expected=403)
    assert call(client, "put", target, b, no, 5).json()["status"] == "rejected"
    item = call(client, "post", url, b, payment(bob, guest), 6, expected=201).json()
    result = call(
        client, "put", url + "/" + item["id"] + "/decision", a, {"decision": "confirm"}, 7
    ).json()
    assert result["decided_by"] == a["user"]["id"]
    assert len(snap(client, b, path)["repayments"]) == 2


def test_concurrent_writes(client):
    a, b, path, alice, bob, guest = setup_group(client)

    def write(key):
        return client.post(
            PREFIX + path + "/repayments",
            json=payment(bob, alice),
            headers={
                "Authorization": "Bearer " + b["access_token"],
                "Idempotency-Key": str(key),
                "If-Match": '"3"',
            },
        )

    key = uuid4()
    with ThreadPoolExecutor(2) as pool:
        first, second = pool.map(write, [key, key])
    assert first.status_code == second.status_code == 201 and first.json() == second.json()
    assert len(snap(client, a, path)["repayments"]) == 1

    def change(name):
        return client.post(
            PREFIX + path + "/members",
            json={"name": name},
            headers={
                "Authorization": "Bearer " + a["access_token"],
                "Idempotency-Key": str(uuid4()),
                "If-Match": '"4"',
            },
        )

    with ThreadPoolExecutor(2) as pool:
        responses = list(pool.map(change, ["Ваня", "Даша"]))
    assert sorted(r.status_code for r in responses) == [201, 412]
    assert snap(client, a, path)["group"]["revision"] == 5


def test_concurrent_refresh(client):
    account = user(client)

    def rotate(_):
        return client.post(PREFIX + "/auth/refresh", json={"refresh_token": account["refresh_token"]})

    with ThreadPoolExecutor(2) as pool:
        responses = list(pool.map(rotate, range(2)))
    assert sorted(r.status_code for r in responses) == [200, 401]


def test_expiration_and_storage(client):
    body = credentials("Оля")
    account = call(client, "post", "/auth/register", body=body, expected=201).json()
    sid = account["session_id"]
    with app.state.pool.connection() as db:
        user_row = db.execute(
            "SELECT password_hash FROM users WHERE id=%s", (account["user"]["id"],)
        ).fetchone()
        assert user_row["password_hash"].startswith("$argon2id$")
        row = db.execute("SELECT * FROM sessions WHERE id=%s", (sid,)).fetchone()
        assert len(row["access_hash"]) == len(row["refresh_hash"]) == 32
        db.execute("UPDATE sessions SET access_expires_at=now()-interval '1 minute' WHERE id=%s", (sid,))
    call(client, "get", "/groups", account, expected=401)
    refreshed = call(
        client, "post", "/auth/refresh", body={"refresh_token": account["refresh_token"]}
    ).json()
    with app.state.pool.connection() as db:
        db.execute(
            "UPDATE sessions SET refresh_expires_at=now()-interval '1 minute' WHERE id=%s", (sid,)
        )
    call(
        client, "post", "/auth/refresh", body={"refresh_token": refreshed["refresh_token"]}, expected=401
    )


def test_failed_write_rolls_back(client, monkeypatch):
    a, b, path, alice, bob, guest = setup_group(client)
    key = uuid4()
    data = expense(alice, bob)
    before = snap(client, a, path)
    original = GroupAccess.bump

    def fail_after_bump(self, db):
        original(self, db)
        raise ApiError(503, "UNAVAILABLE", "Тест отката")

    with monkeypatch.context() as patch:
        patch.setattr(GroupAccess, "bump", fail_after_bump)
        call(client, "post", path + "/expenses", a, data, 3, key, 503)
    assert snap(client, a, path) == before
    call(client, "post", path + "/expenses", a, data, 3, key, 201)
    assert len(snap(client, b, path)["expenses"]) == 1
