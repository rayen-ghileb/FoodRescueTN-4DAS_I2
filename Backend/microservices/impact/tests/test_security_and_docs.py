import time

import jwt
import pytest
from cryptography.hazmat.primitives.asymmetric import rsa

from app import security
from app.main import app
from tests.conftest import token

ADMIN_ONLY = [
    "/api/impact/events",
    "/api/impact/conversion-factors",
    "/api/impact/reports",
    "/api/impact/forecast?month=2027-01",
]


@pytest.mark.parametrize(
    "path",
    ["/api/impact/summary", "/api/impact/governorates", "/api/impact/leaderboard", *ADMIN_ONLY],
)
def test_401_without_token(anonymous, path):
    response = anonymous.get(path)
    assert response.status_code == 401
    assert response.headers["WWW-Authenticate"] == "Bearer"
    assert response.json()["title"] == "Authentication required"


@pytest.mark.parametrize(
    "bad",
    [
        "abc",
        token("ADMIN", exp=int(time.time()) - 10),
        token("ADMIN", iss="http://other/realms/foodrescue"),
        token("ADMIN", key=rsa.generate_private_key(public_exponent=65537, key_size=2048)),
    ],
)
def test_401_with_a_bad_token(anonymous, bad):
    headers = {"Authorization": f"Bearer {bad}"}
    assert anonymous.get("/api/impact/summary", headers=headers).status_code == 401


def test_roles(citizen, donor, admin):
    assert citizen.get("/api/impact/summary").status_code == 200
    assert citizen.get("/api/impact/leaderboard").status_code == 403
    assert donor.get("/api/impact/leaderboard").status_code == 200
    for path in ADMIN_ONLY:
        assert donor.get(path).status_code == 403, path
        assert admin.get(path).status_code == 200, path


def test_malformed_role_claims_give_no_role(anonymous):
    for claim in (None, "ADMIN", {"roles": "ADMIN"}, {"roles": [1]}):
        headers = {"Authorization": f"Bearer {token(realm_access=claim)}"}
        assert anonymous.get("/api/impact/events", headers=headers).status_code == 403


def test_503_when_keycloak_is_down(admin, monkeypatch):
    class Down:
        def get_signing_key_from_jwt(self, _):
            raise jwt.PyJWKClientConnectionError("refused")

    monkeypatch.setattr(security, "jwk_client", Down)
    assert admin.get("/api/impact/summary").status_code == 503


def test_public_endpoints(anonymous):
    assert anonymous.get("/api/impact/hello").json()["instance"] == "impact:127.0.0.1:8084"
    assert anonymous.get("/actuator/health").json()["status"] == "UP"
    assert anonymous.get("/actuator/info").status_code == 200


def test_unknown_path_is_a_problem(anonymous):
    response = anonymous.get("/api/impact/nothing")
    assert response.status_code == 404
    assert response.headers["content-type"] == "application/problem+json"


def test_openapi_describes_security_and_errors(anonymous):
    document = anonymous.get("/v3/api-docs").json()
    assert document["components"]["securitySchemes"]["HTTPBearer"]["scheme"] == "bearer"
    for path, operations in document["paths"].items():
        for name, operation in operations.items():
            assert "422" not in operation["responses"], path
            if path != "/api/impact/hello":
                assert operation["security"] and "401" in operation["responses"], (name, path)
    assert "Problem" in document["components"]["schemas"]
    assert {
        "/api/impact/summary",
        "/api/impact/governorates/{id}",
        "/api/impact/forecast",
        "/api/impact/reports",
    } <= app.openapi()["paths"].keys()
