from datetime import datetime
from uuid import UUID

from sqlalchemy import exists, select
from sqlalchemy.orm import Session

from app.models import ConversionFactor, ImpactEvent


def find_all(db: Session, category: str | None):
    query = select(ConversionFactor)
    if category:
        query = query.where(ConversionFactor.food_category == category)
    query = query.order_by(ConversionFactor.food_category, ConversionFactor.valid_from.desc())
    return db.scalars(query).all()


def find(db: Session, factor_id: UUID) -> ConversionFactor | None:
    return db.get(ConversionFactor, factor_id)


def version_exists(db: Session, category: str, version: str) -> bool:
    return db.scalar(
        select(
            exists().where(
                ConversionFactor.food_category == category, ConversionFactor.version == version
            )
        )
    )


def in_force(db: Session, category: str, moment: datetime) -> ConversionFactor | None:
    return db.scalar(
        select(ConversionFactor)
        .where(ConversionFactor.food_category == category, ConversionFactor.valid_from <= moment)
        .order_by(ConversionFactor.valid_from.desc(), ConversionFactor.version.desc())
        .limit(1)
    )


def is_used(db: Session, factor_id: UUID) -> bool:
    return db.scalar(select(exists().where(ImpactEvent.conversion_factor_id == factor_id)))
