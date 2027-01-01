from sqlalchemy import Select, func, select
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.orm import Session

from app.models import ImpactEvent


def add_if_new(db: Session, values: dict) -> bool:
    """Returns False when the event (or the same pickup/order) is already in the ledger."""
    statement = (
        insert(ImpactEvent).values(**values).on_conflict_do_nothing().returning(ImpactEvent.id)
    )
    return db.scalar(statement) is not None


def find_page(db: Session, period: str | None, governorate: str | None, page: int, size: int):
    query = select(ImpactEvent)
    if period:
        query = query.where(ImpactEvent.period == period)
    if governorate:
        query = query.where(ImpactEvent.governorate == governorate)
    total = db.scalar(select(func.count()).select_from(query.subquery()))
    query = query.order_by(ImpactEvent.occurred_at.desc(), ImpactEvent.id)
    return db.scalars(query.offset(page * size).limit(size)).all(), total


def _totals(*group_by) -> Select:
    return select(
        *group_by,
        func.sum(ImpactEvent.food_kg).label("saved_kg"),
        func.sum(ImpactEvent.meals_estimated).label("meals_estimated"),
        func.sum(ImpactEvent.co2e_avoided_kg).label("co2e_avoided_kg"),
        func.count().label("operations"),
    ).group_by(*group_by)


def donor_months(db: Session, donor_partner_id: str):
    query = _totals(ImpactEvent.period).where(ImpactEvent.donor_partner_id == donor_partner_id)
    return db.execute(query.order_by(ImpactEvent.period)).all()


def leaderboard(db: Session, period: str | None, limit: int):
    query = _totals(ImpactEvent.donor_partner_id).where(ImpactEvent.donor_partner_id.is_not(None))
    if period:
        query = query.where(ImpactEvent.period == period)
    query = query.order_by(func.sum(ImpactEvent.food_kg).desc(), ImpactEvent.donor_partner_id)
    return db.execute(query.limit(limit)).all()
