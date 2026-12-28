from typing import Annotated

from fastapi import APIRouter, Path, Query

from app.periods import Period
from app.routers.common import Authorization, Db, FromMonth, ToMonth, problems
from app.schemas import (
    DonorResponse,
    GovernorateResponse,
    GovernorateTotals,
    LeaderboardEntry,
    SummaryResponse,
)
from app.security import admin_or_donor, any_user
from app.services import dashboard

router = APIRouter(prefix="/api/impact", tags=["Dashboard"])


@router.get(
    "/summary",
    response_model=SummaryResponse,
    responses=problems(400),
    dependencies=[any_user],
    summary="Food saved, meals and CO2e avoided, in total and per month",
)
def summary(db: Db, first: FromMonth = None, last: ToMonth = None):
    return dashboard.summary(db, first, last)


@router.get(
    "/governorates",
    response_model=list[GovernorateTotals],
    responses=problems(400),
    dependencies=[any_user],
    summary="Totals of each governorate, highest first",
)
def governorates(db: Db, first: FromMonth = None, last: ToMonth = None):
    return dashboard.all_governorates(db, first, last)


@router.get(
    "/governorates/{id}",
    response_model=GovernorateResponse,
    responses=problems(400, 404),
    dependencies=[any_user],
    summary="Totals of one governorate",
)
def governorate(
    db: Db,
    id: Annotated[str, Path(description="Id or name of the governorate", examples=["sfax"])],
    first: FromMonth = None,
    last: ToMonth = None,
):
    return dashboard.governorate(db, id, first, last)


@router.get(
    "/donors/{donorPartnerId}",
    response_model=DonorResponse,
    responses=problems(403, 404),
    dependencies=[admin_or_donor],
    summary="Impact of one donor",
)
def donor(
    db: Db,
    donor_partner_id: Annotated[str, Path(alias="donorPartnerId", max_length=64)],
    authorization: Authorization = None,
):
    return dashboard.donor(db, donor_partner_id, authorization)


@router.get(
    "/leaderboard",
    response_model=list[LeaderboardEntry],
    responses=problems(400, 403),
    dependencies=[admin_or_donor],
    summary="Donors who saved the most food",
)
def leaderboard(
    db: Db,
    period: Annotated[Period | None, Query(description="One month only (YYYY-MM)")] = None,
    limit: Annotated[int, Query(ge=1, le=50)] = 10,
    authorization: Authorization = None,
):
    return dashboard.leaderboard(db, period, limit, authorization)
