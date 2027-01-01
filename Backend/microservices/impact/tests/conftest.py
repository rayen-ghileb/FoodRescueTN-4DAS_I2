import json
import os
import time
import uuid
from pathlib import Path

import jwt
import psycopg
import pytest
from cryptography.hazmat.primitives.asymmetric import rsa

# The tests need PostgreSQL. In Backend: docker compose up -d --wait postgres
SERVER = os.getenv("TEST_DB_SERVER", "postgres:postgres@localhost:5540")
ISSUER = "http://keycloak.test/realms/foodrescue"

os.environ |= {
    "DATABASE_URL": f"postgresql+psycopg://{SERVER}/impact_test",
    "EUREKA_ENABLED": "false",
    "RABBITMQ_ENABLED": "false",
    "SECURITY_ENABLED": "true",
    "KEYCLOAK_ISSUER_URI": ISSUER,
}

from alembic import command  # noqa: E402
from alembic.config import Config  # noqa: E402
from fastapi.testclient import TestClient  # noqa: E402
from sqlalchemy import text  # noqa: E402

from app import messaging, security  # noqa: E402
from app.database import SessionLocal, engine  # noqa: E402
from app.main import app  # noqa: E402

KEY = rsa.generate_private_key(public_exponent=65537, key_size=2048)


@pytest.fixture(scope="session", autouse=True)
def database():
    with psycopg.connect(f"postgresql://{SERVER}/postgres", autocommit=True) as admin:
        admin.execute("DROP DATABASE IF EXISTS impact_test WITH (FORCE)")
        admin.execute("CREATE DATABASE impact_test")
    command.upgrade(Config(Path(__file__).parent.parent / "alembic.ini"), "head")
    yield
    engine.dispose()


@pytest.fixture(autouse=True)
def clean_tables():
    yield
    with SessionLocal() as db:
        db.execute(text("TRUNCATE impact_event, impact_summary, demand_forecast, report_export"))
        db.execute(text("DELETE FROM conversion_factor WHERE version <> '2026.1'"))
        db.commit()


@pytest.fixture(autouse=True)
def keycloak_keys(monkeypatch):
    class Keys:
        def get_signing_key_from_jwt(self, token):
            jwt.get_unverified_header(token)
            return jwt.PyJWK(
                json.loads(jwt.algorithms.RSAAlgorithm.to_jwk(KEY.public_key())), algorithm="RS256"
            )

    monkeypatch.setattr(security, "jwk_client", Keys)


def token(*roles: str, key=KEY, **claims) -> str:
    payload = {
        "sub": str(uuid.uuid4()),
        "iss": ISSUER,
        "exp": int(time.time()) + 300,
        "realm_access": {"roles": list(roles)},
        **claims,
    }
    return jwt.encode(payload, key, algorithm="RS256")


def client_with(*roles: str) -> TestClient:
    return TestClient(app, headers={"Authorization": f"Bearer {token(*roles)}"})


@pytest.fixture
def anonymous():
    return TestClient(app)


@pytest.fixture
def admin():
    return client_with("ADMIN")


@pytest.fixture
def donor():
    return client_with("DONOR")


@pytest.fixture
def citizen():
    return client_with("CITIZEN")


def delivery(kg=10, governorate="Sfax", **fields) -> dict:
    return {
        "eventId": str(uuid.uuid4()),
        "pickupId": str(uuid.uuid4()),
        "foodKg": kg,
        "governorate": governorate,
        "occurredAt": "2026-11-10T10:00:00Z",
        **fields,
    }


def basket(kg=2, governorate="Tunis", **fields) -> dict:
    event = delivery(kg, governorate, **fields)
    event["orderId"] = event.pop("pickupId")
    return event


def receive(event: dict) -> bool:
    key = "delivery.completed" if "pickupId" in event else "basket.collected"
    return messaging.handle(key, json.dumps(event).encode())
