import json
import logging
from pathlib import Path

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from psycopg import OperationalError
from psycopg_pool import PoolTimeout
from starlette.exceptions import HTTPException

from . import auth, finance, groups
from .core import DB, ApiError, lifespan

PREFIX = "/api/v1"
CONTRACT = Path(__file__).resolve().parents[2] / "api/mvp/openapi.json"
app = FastAPI(title="Мы скидываемся — MVP", lifespan=lifespan, redoc_url=None)
for router in (auth.router, groups.router, finance.router):
    app.include_router(router, prefix=PREFIX)


def openapi():
    schema = json.loads(CONTRACT.read_text())
    schema["servers"] = [{"url": PREFIX}]
    return schema


app.openapi = openapi


@app.middleware("http")
async def no_store(request: Request, call_next):
    response = await call_next(request)
    response.headers["Cache-Control"] = "no-store"
    return response


@app.exception_handler(ApiError)
async def api_error(request, exc):
    return exc.response()


@app.exception_handler(RequestValidationError)
async def bad_input(request, exc):
    error = exc.errors()[0]
    where, *path = error["loc"]
    field = ".".join(map(str, path)) or None
    if where != "body" or error["type"] == "json_invalid":
        return ApiError(400, "BAD_REQUEST", "Проверьте параметры запроса.", field).response()
    message = "Проверьте данные запроса."
    if error["type"] == "value_error":
        message = str(error.get("ctx", {}).get("error", message))
    return ApiError(422, "VALIDATION_ERROR", message, field).response()


@app.exception_handler(HTTPException)
async def http_error(request, exc):
    return ApiError(exc.status_code, "HTTP_ERROR", "Запрос недоступен.").response()


@app.exception_handler(PoolTimeout)
@app.exception_handler(OperationalError)
async def unavailable(request, exc):
    return ApiError(503, "UNAVAILABLE", "База данных недоступна.").response()


@app.exception_handler(Exception)
async def server_error(request, exc):
    error = ApiError(500, "SERVER_ERROR", "Ошибка сервера.")
    logging.error("request_id=%s error=%s", error.content["request_id"], type(exc).__name__)
    return error.response()


@app.get("/health", include_in_schema=False)
def health(db: DB):
    db.execute("SELECT 1")
    return {"status": "ok"}
