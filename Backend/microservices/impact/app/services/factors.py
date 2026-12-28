from uuid import UUID

from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.errors import Conflict, NotFound
from app.models import ConversionFactor
from app.periods import now
from app.repositories import factors
from app.schemas import FactorCreate, FactorUpdate

# Used when an event has no category, or one without its own factor.
DEFAULT_CATEGORY = "OTHER"


def get(db: Session, factor_id: UUID) -> ConversionFactor:
    factor = factors.find(db, factor_id)
    if factor is None:
        raise NotFound(f"Conversion factor {factor_id} does not exist")
    return factor


def create(db: Session, request: FactorCreate) -> ConversionFactor:
    if factors.version_exists(db, request.food_category, request.version):
        raise Conflict(f"Version {request.version} already exists for {request.food_category}")
    factor = ConversionFactor(**request.model_dump())
    db.add(factor)
    try:
        db.commit()
    except IntegrityError as exc:  # same version created at the same time
        raise Conflict(
            f"Version {request.version} already exists for {request.food_category}"
        ) from exc
    return factor


def update(db: Session, factor_id: UUID, request: FactorUpdate) -> ConversionFactor:
    factor = _unused(db, factor_id)
    for field, value in request.model_dump().items():
        setattr(factor, field, value)
    _commit_with_default(db)
    return factor


def delete(db: Session, factor_id: UUID) -> None:
    db.delete(_unused(db, factor_id))
    _commit_with_default(db)


def _unused(db: Session, factor_id: UUID) -> ConversionFactor:
    factor = get(db, factor_id)
    if factors.is_used(db, factor_id):
        raise Conflict("This factor was already applied to events: create a new version instead")
    return factor


def _commit_with_default(db: Session) -> None:
    try:
        db.flush()
        if factors.in_force(db, DEFAULT_CATEGORY, now()) is None:
            raise Conflict(f"Category {DEFAULT_CATEGORY} must keep a factor in force")
        db.commit()
    except IntegrityError as exc:  # an event used the factor in the meantime
        raise Conflict("This factor was already applied to events") from exc
