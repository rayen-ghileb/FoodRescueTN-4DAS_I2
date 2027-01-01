from typing import Annotated

from fastapi import APIRouter, Query

from app import governorates
from app.errors import BadRequest
from app.periods import Period
from app.repositories import events
from app.routers.common import Db, problems
from app.schemas import EventPage
from app.security import admin_only

router = APIRouter(prefix="/api/impact/events", tags=["Event ledger"], dependencies=[admin_only])


@router.get(
    "",
    response_model=EventPage,
    responses=problems(400, 403),
    summary="Deliveries and baskets already counted, most recent first",
)
def find_events(
    db: Db,
    period: Annotated[Period | None, Query(description="YYYY-MM")] = None,
    governorate: Annotated[str | None, Query(examples=["sfax"])] = None,
    page: Annotated[int, Query(ge=0)] = 0,
    size: Annotated[int, Query(ge=1, le=100)] = 20,
):
    name = governorates.find(governorate) if governorate else None
    if governorate and name is None:
        raise BadRequest(f"Governorate '{governorate}' does not exist")
    items, total = events.find_page(db, period, name, page, size)
    return {"items": items, "page": page, "size": size, "total": total}
