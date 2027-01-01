import uuid
from datetime import datetime
from decimal import Decimal

from sqlalchemy import select
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.orm import Session

from app.models import DemandForecast


def save(
    db: Session,
    governorate: str,
    month: str,
    kg: Decimal,
    model: str,
    months_of_history: int,
    generated_at: datetime,
) -> None:
    values = {
        "expected_demand_kg": kg,
        "model_version": model,
        "months_of_history": months_of_history,
        "generated_at": generated_at,
    }
    statement = insert(DemandForecast).values(
        id=uuid.uuid4(), governorate=governorate, target_month=month, **values
    )
    db.execute(
        statement.on_conflict_do_update(constraint="uq_forecast_governorate_month", set_=values)
    )


def find_by_month(db: Session, month: str):
    return db.scalars(
        select(DemandForecast)
        .where(DemandForecast.target_month == month)
        .order_by(DemandForecast.expected_demand_kg.desc(), DemandForecast.governorate)
    ).all()
