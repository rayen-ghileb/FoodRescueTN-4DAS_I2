import uuid
from datetime import datetime
from decimal import Decimal

from sqlalchemy import (
    CheckConstraint,
    DateTime,
    ForeignKey,
    Index,
    Numeric,
    String,
    Text,
    UniqueConstraint,
    func,
)
from sqlalchemy.orm import Mapped, mapped_column

from app.database import Base


class ConversionFactor(Base):
    __tablename__ = "conversion_factor"
    __table_args__ = (
        UniqueConstraint("food_category", "version", name="uq_factor_category_version"),
        CheckConstraint("meals_per_kg >= 0 AND co2e_per_kg >= 0", name="ck_factor_positive"),
    )

    id: Mapped[uuid.UUID] = mapped_column(primary_key=True, default=uuid.uuid4)
    food_category: Mapped[str] = mapped_column(String(50))
    meals_per_kg: Mapped[Decimal] = mapped_column(Numeric(8, 3))
    co2e_per_kg: Mapped[Decimal] = mapped_column(Numeric(8, 3))
    version: Mapped[str] = mapped_column(String(20))
    valid_from: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    source: Mapped[str | None] = mapped_column(String(255))


class ImpactEvent(Base):
    """One row per completed delivery or collected basket."""

    __tablename__ = "impact_event"
    __table_args__ = (
        UniqueConstraint("source_event_id", name="uq_impact_event_source_event"),
        # The same pickup or order must not count twice, even under a new event id.
        UniqueConstraint("source_type", "source_id", name="uq_impact_event_source"),
        CheckConstraint("food_kg > 0", name="ck_impact_event_food_kg"),
        Index("ix_impact_event_donor", "donor_partner_id", "occurred_at"),
        Index("ix_impact_event_period", "period"),
    )

    id: Mapped[uuid.UUID] = mapped_column(primary_key=True, default=uuid.uuid4)
    source_event_id: Mapped[uuid.UUID]
    source_type: Mapped[str] = mapped_column(String(30))
    source_id: Mapped[uuid.UUID]
    # Partner Registry uses numeric ids, so this is kept as text and never as a foreign key.
    donor_partner_id: Mapped[str | None] = mapped_column(String(64))
    governorate: Mapped[str] = mapped_column(String(50))
    food_category: Mapped[str] = mapped_column(String(50))
    food_kg: Mapped[Decimal] = mapped_column(Numeric(12, 3))
    meals_estimated: Mapped[Decimal] = mapped_column(Numeric(14, 3))
    co2e_avoided_kg: Mapped[Decimal] = mapped_column(Numeric(14, 3))
    conversion_factor_id: Mapped[uuid.UUID] = mapped_column(ForeignKey("conversion_factor.id"))
    period: Mapped[str] = mapped_column(String(7))
    occurred_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    recorded_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now()
    )


class ImpactSummary(Base):
    """Totals per month and governorate, updated with each event."""

    __tablename__ = "impact_summary"
    __table_args__ = (
        UniqueConstraint("period", "governorate", name="uq_summary_period_governorate"),
    )

    id: Mapped[uuid.UUID] = mapped_column(primary_key=True, default=uuid.uuid4)
    period: Mapped[str] = mapped_column(String(7))
    governorate: Mapped[str] = mapped_column(String(50))
    saved_kg: Mapped[Decimal] = mapped_column(Numeric(14, 3))
    meals_estimated: Mapped[Decimal] = mapped_column(Numeric(16, 3))
    co2e_avoided_kg: Mapped[Decimal] = mapped_column(Numeric(16, 3))
    event_count: Mapped[int]


class DemandForecast(Base):
    __tablename__ = "demand_forecast"
    __table_args__ = (
        UniqueConstraint("governorate", "target_month", name="uq_forecast_governorate_month"),
    )

    id: Mapped[uuid.UUID] = mapped_column(primary_key=True, default=uuid.uuid4)
    governorate: Mapped[str] = mapped_column(String(50))
    target_month: Mapped[str] = mapped_column(String(7))
    expected_demand_kg: Mapped[Decimal] = mapped_column(Numeric(14, 3))
    model_version: Mapped[str] = mapped_column(String(30))
    months_of_history: Mapped[int]
    generated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))


class ReportExport(Base):
    __tablename__ = "report_export"
    __table_args__ = (Index("ix_report_period", "period"),)

    id: Mapped[uuid.UUID] = mapped_column(primary_key=True, default=uuid.uuid4)
    period: Mapped[str] = mapped_column(String(7))
    format: Mapped[str] = mapped_column(String(10))
    status: Mapped[str] = mapped_column(String(20))
    # Kept in the database so that every instance of the service can serve the file.
    content: Mapped[str] = mapped_column(Text)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
