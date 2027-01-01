"""Every error leaves the service as an RFC 9457 problem (application/problem+json)."""

import logging
from http import HTTPStatus

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from sqlalchemy.exc import OperationalError
from starlette.exceptions import HTTPException as StarletteHTTPException

log = logging.getLogger(__name__)


class ApiError(Exception):
    status = 500
    title = "Internal error"
    type = "internal"
    headers: dict[str, str] | None = None

    def __init__(self, detail: str):
        super().__init__(detail)
        self.detail = detail


class BadRequest(ApiError):
    status, title, type = 400, "Invalid request", "bad-request"


class Unauthorized(ApiError):
    status, title, type = 401, "Authentication required", "unauthorized"
    headers = {"WWW-Authenticate": "Bearer"}


class Forbidden(ApiError):
    status, title, type = 403, "Access denied", "forbidden"


class NotFound(ApiError):
    status, title, type = 404, "Resource not found", "not-found"


class Conflict(ApiError):
    status, title, type = 409, "Business rule violated", "business-rule"


class ServiceUnavailable(ApiError):
    status, title, type = 503, "Service unavailable", "service-unavailable"


def problem(
    request: Request,
    status: int,
    title: str,
    type_: str,
    detail: str,
    headers: dict[str, str] | None = None,
    **extra,
) -> JSONResponse:
    body = {
        "type": f"/problems/{type_}",
        "title": title,
        "status": status,
        "detail": detail,
        "instance": request.url.path,
        **extra,
    }
    return JSONResponse(body, status, headers=headers, media_type="application/problem+json")


def register_error_handlers(app: FastAPI) -> None:
    @app.exception_handler(ApiError)
    def api_error(request: Request, exc: ApiError):
        return problem(request, exc.status, exc.title, exc.type, exc.detail, exc.headers)

    @app.exception_handler(RequestValidationError)
    def validation_error(request: Request, exc: RequestValidationError):
        errors = {}
        for error in exc.errors():
            # loc is ("query", "month") or ("body", "mealsPerKg"): keep the field name
            field = ".".join(str(part) for part in error["loc"][1:]) or str(error["loc"][0])
            errors.setdefault(field, error["msg"].removeprefix("Value error, "))
        return problem(
            request,
            400,
            "Validation failed",
            "validation",
            "One or more fields are invalid",
            errors=errors,
        )

    @app.exception_handler(StarletteHTTPException)
    def http_error(request: Request, exc: StarletteHTTPException):
        title = HTTPStatus(exc.status_code).phrase
        return problem(request, exc.status_code, title, "http", str(exc.detail), exc.headers)

    @app.exception_handler(OperationalError)
    def database_error(request: Request, exc: OperationalError):
        log.error("Database unavailable: %s", exc.orig)
        return problem(
            request,
            503,
            "Service unavailable",
            "service-unavailable",
            "The impact database is not available",
        )
