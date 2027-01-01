from typing import Annotated

from fastapi import Depends, Header, Query
from sqlalchemy.orm import Session

from app.database import get_db
from app.periods import Period
from app.schemas import Problem

Db = Annotated[Session, Depends(get_db)]
FromMonth = Annotated[
    Period | None, Query(alias="from", description="First month (YYYY-MM)", examples=["2026-01"])
]
ToMonth = Annotated[
    Period | None, Query(alias="to", description="Last month (YYYY-MM)", examples=["2026-12"])
]
Authorization = Annotated[str | None, Header(include_in_schema=False)]

_DESCRIPTIONS = {
    400: "Invalid parameter or body",
    401: "Missing, invalid or expired token",
    403: "The token does not have the required role",
    404: "Resource not found",
    409: "Business rule violated",
    503: "Database or authentication server unavailable",
}


def problems(*statuses: int) -> dict:
    """OpenAPI description of the errors a route can return."""
    return {
        status: {
            "description": _DESCRIPTIONS[status],
            "content": {
                "application/problem+json": {
                    "schema": {"$ref": f"#/components/schemas/{Problem.__name__}"}
                }
            },
        }
        for status in (*statuses, 401, 503)
    }
