from datetime import datetime, timedelta
from decimal import Decimal
from enum import StrEnum
from typing import Annotated
from uuid import UUID

from pydantic import BaseModel, ConfigDict, Field, PlainSerializer, field_validator
from pydantic.alias_generators import to_camel

from app.periods import TUNIS, Period, now

# Decimals are stored exactly and sent as JSON numbers, like the other services do.
Kg = Annotated[Decimal, PlainSerializer(lambda v: round(float(v), 3), return_type=float)]
Meals = Annotated[Decimal, PlainSerializer(lambda v: round(v), return_type=int)]


class Schema(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True, from_attributes=True)


# ---- events received from RabbitMQ ----


class CompletedOperation(Schema):
    event_id: UUID
    source_id: UUID
    food_kg: Decimal = Field(gt=0, le=100_000, max_digits=12, decimal_places=3)
    governorate: str | None = None
    donor_partner_id: str | None = Field(None, max_length=64)
    food_category: str | None = Field(None, max_length=50)
    occurred_at: datetime = Field(default_factory=now)

    @field_validator("donor_partner_id", mode="before")
    @classmethod
    def donor_id_as_text(cls, value):
        return str(value) if isinstance(value, int) else value

    @field_validator("occurred_at")
    @classmethod
    def check_date(cls, value: datetime) -> datetime:
        if value.tzinfo is None:  # Java LocalDateTime has no offset
            value = value.replace(tzinfo=TUNIS)
        if value > now() + timedelta(days=1):
            raise ValueError("occurredAt cannot be in the future")
        return value


class DeliveryCompleted(CompletedOperation):
    source_id: UUID = Field(alias="pickupId")


class BasketCollected(CompletedOperation):
    source_id: UUID = Field(alias="orderId")


# ---- dashboard ----


class Totals(Schema):
    saved_kg: Kg = Field(examples=[1250.5])
    meals_estimated: Meals = Field(examples=[2501])
    co2e_avoided_kg: Kg = Field(alias="co2eAvoidedKg", examples=[2875.4])
    operations: int = Field(description="Completed deliveries and collected baskets", examples=[84])


class MonthTotals(Totals):
    period: str = Field(examples=["2026-12"])


class SummaryResponse(Totals):
    months: list[MonthTotals]


class GovernorateTotals(Totals):
    id: str = Field(examples=["sidi-bouzid"])
    governorate: str = Field(examples=["Sidi Bouzid"])


class GovernorateResponse(GovernorateTotals):
    months: list[MonthTotals]


class DonorResponse(Totals):
    donor_partner_id: str = Field(examples=["3"])
    donor_name: str | None = Field(
        description="From Partner Registry; null when that service does not answer",
        examples=["Boulangerie El Medina"],
    )
    months: list[MonthTotals]


class LeaderboardEntry(Totals):
    rank: int = Field(examples=[1])
    donor_partner_id: str = Field(examples=["3"])
    donor_name: str | None = Field(
        description="From Partner Registry; null when that service does not answer",
        examples=["Boulangerie El Medina"],
    )


class EventResponse(Schema):
    id: UUID
    source_event_id: UUID
    source_type: str = Field(examples=["DELIVERY"])
    source_id: UUID
    donor_partner_id: str | None
    governorate: str
    food_category: str
    food_kg: Kg
    meals_estimated: Meals
    co2e_avoided_kg: Kg = Field(alias="co2eAvoidedKg")
    conversion_factor_id: UUID
    period: str
    occurred_at: datetime


class EventPage(Schema):
    items: list[EventResponse]
    page: int
    size: int
    total: int


# ---- conversion factors ----

Rate = Annotated[Decimal, Field(ge=0, le=1000, max_digits=8, decimal_places=3)]


class FactorUpdate(Schema):
    meals_per_kg: Rate = Field(examples=[2.0])
    co2e_per_kg: Rate = Field(alias="co2ePerKg", examples=[2.5])
    valid_from: datetime = Field(default_factory=now, description="Default: now")
    source: str | None = Field(None, max_length=255, examples=["FAO 2013"])

    @field_validator("valid_from")
    @classmethod
    def with_offset(cls, value: datetime) -> datetime:
        return value if value.tzinfo else value.replace(tzinfo=TUNIS)


class FactorCreate(FactorUpdate):
    food_category: str = Field(min_length=1, max_length=50, examples=["BAKERY"])
    version: str = Field(min_length=1, max_length=20, examples=["2027.1"])

    @field_validator("food_category", "version")
    @classmethod
    def not_blank(cls, value: str) -> str:
        if not value.strip():
            raise ValueError("must not be blank")
        return value.strip()

    @field_validator("food_category")
    @classmethod
    def upper(cls, value: str) -> str:
        return value.upper()


class FactorResponse(Schema):
    id: UUID
    food_category: str
    meals_per_kg: Kg
    co2e_per_kg: Kg = Field(alias="co2ePerKg")
    version: str
    valid_from: datetime
    source: str | None


# ---- forecasts and reports ----


class ForecastRequest(Schema):
    month: Period = Field(examples=["2027-01"])


class ForecastItem(Schema):
    governorate: str
    target_month: str
    expected_demand_kg: Kg
    model_version: str
    months_of_history: int
    generated_at: datetime


class ForecastResponse(Schema):
    month: str
    total_expected_kg: Kg
    items: list[ForecastItem]


class ReportFormat(StrEnum):
    CSV = "CSV"


class ReportRequest(Schema):
    period: Period = Field(examples=["2026-12"])
    format: ReportFormat = ReportFormat.CSV


class ReportResponse(Schema):
    id: UUID
    period: str
    format: str
    status: str = Field(examples=["READY"])
    file_url: str = Field(examples=["/api/impact/reports/{id}/download"])
    created_at: datetime


class Problem(BaseModel):
    """RFC 9457 error body."""

    type: str = Field(examples=["/problems/validation"])
    title: str
    status: int
    detail: str
    instance: str
    errors: dict[str, str] | None = Field(None, description="Only for validation errors")
