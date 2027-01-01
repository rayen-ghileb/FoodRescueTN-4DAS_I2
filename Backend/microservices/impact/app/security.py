"""Checks the Keycloak access token and its realm roles."""

from functools import lru_cache

import jwt
from fastapi import Depends
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from jwt import PyJWKClient

from app.config import get_settings
from app.errors import Forbidden, ServiceUnavailable, Unauthorized

ADMIN = "ADMIN"
DONOR = "DONOR"

bearer = HTTPBearer(auto_error=False, bearerFormat="JWT", description="Keycloak access token")


@lru_cache
def jwk_client() -> PyJWKClient:
    return PyJWKClient(get_settings().jwk_set_uri, cache_keys=True, timeout=5)


def decode_token(token: str) -> dict:
    settings = get_settings()
    try:
        key = jwk_client().get_signing_key_from_jwt(token).key
        return jwt.decode(
            token,
            key,
            algorithms=["RS256"],
            issuer=settings.keycloak_issuer_uri,
            options={"require": ["exp", "iss", "sub"], "verify_aud": False},
        )
    except jwt.PyJWKClientConnectionError as exc:
        raise ServiceUnavailable("The authentication server is not available") from exc
    except jwt.PyJWTError as exc:
        raise Unauthorized("The access token is invalid or expired") from exc


def realm_roles(claims: dict) -> set[str]:
    realm_access = claims.get("realm_access")
    roles = realm_access.get("roles") if isinstance(realm_access, dict) else None
    return {r for r in roles if isinstance(r, str)} if isinstance(roles, list) else set()


def current_roles(
    credentials: HTTPAuthorizationCredentials | None = Depends(bearer),
) -> set[str]:
    if not get_settings().security_enabled:
        return {ADMIN, DONOR}
    if credentials is None:
        raise Unauthorized("A bearer token is required")
    return realm_roles(decode_token(credentials.credentials))


def require_roles(*allowed: str):
    def check(roles: set[str] = Depends(current_roles)) -> None:
        if not roles.intersection(allowed):
            raise Forbidden(f"This operation requires one of these roles: {', '.join(allowed)}")

    return check


any_user = Depends(current_roles)
admin_only = Depends(require_roles(ADMIN))
admin_or_donor = Depends(require_roles(ADMIN, DONOR))
