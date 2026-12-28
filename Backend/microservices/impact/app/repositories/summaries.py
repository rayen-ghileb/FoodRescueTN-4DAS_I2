import uuid

from sqlalchemy import func, select
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.orm import Session

from app.models import ImpactSummary

TOTALS = (
    func.sum(ImpactSummary.saved_kg).label("saved_kg"),
    func.sum(ImpactSummary.meals_estimated).label("meals_estimated"),
    func.sum(ImpactSummary.co2e_avoided_kg).label("co2e_avoided_kg"),
    func.sum(ImpactSummary.event_count).label("operations"),
)


def add(db: Session, period: str, governorate: str, kg, meals, co2e) -> None:
    """Adds to the row of the month and governorate, in one statement so no update is lost."""
    statement = insert(ImpactSummary).values(
        id=uuid.uuid4(),
        period=period,
        governorate=governorate,
        saved_kg=kg,
        meals_estimated=meals,
        co2e_avoided_kg=co2e,
        event_count=1,
    )
    new = statement.excluded
    db.execute(
        statement.on_conflict_do_update(
            constraint="uq_summary_period_governorate",
            set_={
                "saved_kg": ImpactSummary.saved_kg + new.saved_kg,
                "meals_estimated": ImpactSummary.meals_estimated + new.meals_estimated,
                "co2e_avoided_kg": ImpactSummary.co2e_avoided_kg + new.co2e_avoided_kg,
                "event_count": ImpactSummary.event_count + 1,
            },
        )
    )


def _between(query, first: str | None, last: str | None):
    if first:
        query = query.where(ImpactSummary.period >= first)
    if last:
        query = query.where(ImpactSummary.period <= last)
    return query


def by_month(db: Session, first: str | None, last: str | None, governorate: str | None = None):
    query = _between(select(ImpactSummary.period, *TOTALS), first, last)
    if governorate:
        query = query.where(ImpactSummary.governorate == governorate)
    return db.execute(query.group_by(ImpactSummary.period).order_by(ImpactSummary.period)).all()


def by_governorate(db: Session, first: str | None, last: str | None):
    query = _between(select(ImpactSummary.governorate, *TOTALS), first, last)
    query = query.group_by(ImpactSummary.governorate)
    return db.execute(
        query.order_by(func.sum(ImpactSummary.saved_kg).desc(), ImpactSummary.governorate)
    ).all()


def monthly_kg(db: Session, before: str):
    """(governorate, period, kg) of every month before the given one."""
    return db.execute(
        select(ImpactSummary.governorate, ImpactSummary.period, ImpactSummary.saved_kg)
        .where(ImpactSummary.period < before)
        .order_by(ImpactSummary.governorate, ImpactSummary.period)
    ).all()
