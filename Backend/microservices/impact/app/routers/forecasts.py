from typing import Annotated

from fastapi import APIRouter, Query

from app.periods import Period
from app.routers.common import Db, problems
from app.schemas import ForecastRequest, ForecastResponse
from app.security import admin_only
from app.services import forecasts

router = APIRouter(prefix="/api/impact/forecast", tags=["Forecast"], dependencies=[admin_only])


@router.post(
    "",
    response_model=ForecastResponse,
    responses=problems(400, 403),
    summary="Compute the forecast of a month from the history (up to 6 months ahead)",
)
def generate_forecast(db: Db, request: ForecastRequest):
    forecasts.generate(db, request.month)
    return forecasts.find(db, request.month)


@router.get(
    "",
    response_model=ForecastResponse,
    responses=problems(400, 403),
    summary="Last forecast computed for a month",
)
def get_forecast(db: Db, month: Annotated[Period, Query(examples=["2027-01"])]):
    return forecasts.find(db, month)
