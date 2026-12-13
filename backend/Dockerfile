FROM python:3.12-slim AS base
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1
WORKDIR /srv/backend
COPY backend/requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt && useradd --create-home app && mkdir /state && chown app /state
COPY api/mvp/openapi.json /srv/api/mvp/openapi.json

FROM base AS test
COPY backend/requirements-test.txt .
RUN pip install --no-cache-dir -r requirements-test.txt
COPY backend/app app
COPY backend/tests tests
USER app
CMD ["python", "-m", "pytest", "-q", "-p", "no:cacheprovider"]

FROM base AS server
COPY backend/app app
USER app
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000", "--no-access-log"]
