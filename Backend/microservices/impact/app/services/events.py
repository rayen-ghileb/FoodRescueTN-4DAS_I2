import logging
import uuid

from sqlalchemy.orm import Session

from app import governorates
from app.periods import now, period_of
from app.repositories import events, factors, summaries
from app.schemas import CompletedOperation
from app.services.factors import DEFAULT_CATEGORY

log = logging.getLogger(__name__)

DELIVERY = "DELIVERY"
BASKET = "BASKET"


def record(db: Session, source_type: str, operation: CompletedOperation) -> bool:
    """Writes the event and its monthly totals in one transaction.

    Returns False if the operation was already counted.
    """
    category = (operation.food_category or DEFAULT_CATEGORY).strip().upper()
    factor = factors.in_force(db, category, now()) or factors.in_force(db, DEFAULT_CATEGORY, now())
    if factor is None:
        raise RuntimeError(f"No conversion factor in force for {DEFAULT_CATEGORY}")

    governorate = governorates.find(operation.governorate or "")
    if governorate is None:
        log.warning(
            "Event %s has no valid governorate (%r)", operation.event_id, operation.governorate
        )
        governorate = governorates.UNKNOWN

    kg = operation.food_kg
    meals = kg * factor.meals_per_kg
    co2e = kg * factor.co2e_per_kg
    period = period_of(operation.occurred_at)

    is_new = events.add_if_new(
        db,
        {
            "id": uuid.uuid4(),
            "source_event_id": operation.event_id,
            "source_type": source_type,
            "source_id": operation.source_id,
            "donor_partner_id": operation.donor_partner_id,
            "governorate": governorate,
            "food_category": category,
            "food_kg": kg,
            "meals_estimated": meals,
            "co2e_avoided_kg": co2e,
            "conversion_factor_id": factor.id,
            "period": period,
            "occurred_at": operation.occurred_at,
        },
    )
    if is_new:
        summaries.add(db, period, governorate, kg, meals, co2e)
    db.commit()
    return is_new
