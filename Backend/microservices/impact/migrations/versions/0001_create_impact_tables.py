"""create impact tables"""

import uuid
from datetime import UTC, datetime

import sqlalchemy as sa
from alembic import op

revision = "0001"
down_revision = None
branch_labels = None
depends_on = None

# 1 meal = 500 g of food for every category.
# CO2e per kg: FAO 2013 for OTHER (3.3 Gt for 1.3 Gt of wasted food),
# Poore & Nemecek 2018 for the categories.
DEFAULT_FACTORS = [
    ("OTHER", 2.0, 2.5, "FAO, Food wastage footprint, 2013"),
    ("BAKERY", 2.0, 1.6, "Poore & Nemecek 2018, wheat and rye bread"),
    ("DAIRY", 2.0, 3.2, "Poore & Nemecek 2018, milk"),
    ("VEGETABLES", 2.0, 0.5, "Poore & Nemecek 2018, other vegetables"),
]


def upgrade() -> None:
    factor = op.create_table(
        "conversion_factor",
        sa.Column("id", sa.Uuid(), nullable=False),
        sa.Column("food_category", sa.String(length=50), nullable=False),
        sa.Column("meals_per_kg", sa.Numeric(precision=8, scale=3), nullable=False),
        sa.Column("co2e_per_kg", sa.Numeric(precision=8, scale=3), nullable=False),
        sa.Column("version", sa.String(length=20), nullable=False),
        sa.Column("valid_from", sa.DateTime(timezone=True), nullable=False),
        sa.Column("source", sa.String(length=255), nullable=True),
        sa.CheckConstraint("meals_per_kg >= 0 AND co2e_per_kg >= 0", name="ck_factor_positive"),
        sa.PrimaryKeyConstraint("id"),
        sa.UniqueConstraint("food_category", "version", name="uq_factor_category_version"),
    )
    op.create_table(
        "demand_forecast",
        sa.Column("id", sa.Uuid(), nullable=False),
        sa.Column("governorate", sa.String(length=50), nullable=False),
        sa.Column("target_month", sa.String(length=7), nullable=False),
        sa.Column("expected_demand_kg", sa.Numeric(precision=14, scale=3), nullable=False),
        sa.Column("model_version", sa.String(length=30), nullable=False),
        sa.Column("months_of_history", sa.Integer(), nullable=False),
        sa.Column("generated_at", sa.DateTime(timezone=True), nullable=False),
        sa.PrimaryKeyConstraint("id"),
        sa.UniqueConstraint("governorate", "target_month", name="uq_forecast_governorate_month"),
    )
    op.create_table(
        "impact_summary",
        sa.Column("id", sa.Uuid(), nullable=False),
        sa.Column("period", sa.String(length=7), nullable=False),
        sa.Column("governorate", sa.String(length=50), nullable=False),
        sa.Column("saved_kg", sa.Numeric(precision=14, scale=3), nullable=False),
        sa.Column("meals_estimated", sa.Numeric(precision=16, scale=3), nullable=False),
        sa.Column("co2e_avoided_kg", sa.Numeric(precision=16, scale=3), nullable=False),
        sa.Column("event_count", sa.Integer(), nullable=False),
        sa.PrimaryKeyConstraint("id"),
        sa.UniqueConstraint("period", "governorate", name="uq_summary_period_governorate"),
    )
    op.create_table(
        "report_export",
        sa.Column("id", sa.Uuid(), nullable=False),
        sa.Column("period", sa.String(length=7), nullable=False),
        sa.Column("format", sa.String(length=10), nullable=False),
        sa.Column("status", sa.String(length=20), nullable=False),
        sa.Column("content", sa.Text(), nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
        sa.PrimaryKeyConstraint("id"),
    )
    op.create_index("ix_report_period", "report_export", ["period"], unique=False)
    op.create_table(
        "impact_event",
        sa.Column("id", sa.Uuid(), nullable=False),
        sa.Column("source_event_id", sa.Uuid(), nullable=False),
        sa.Column("source_type", sa.String(length=30), nullable=False),
        sa.Column("source_id", sa.Uuid(), nullable=False),
        sa.Column("donor_partner_id", sa.String(length=64), nullable=True),
        sa.Column("governorate", sa.String(length=50), nullable=False),
        sa.Column("food_category", sa.String(length=50), nullable=False),
        sa.Column("food_kg", sa.Numeric(precision=12, scale=3), nullable=False),
        sa.Column("meals_estimated", sa.Numeric(precision=14, scale=3), nullable=False),
        sa.Column("co2e_avoided_kg", sa.Numeric(precision=14, scale=3), nullable=False),
        sa.Column("conversion_factor_id", sa.Uuid(), nullable=False),
        sa.Column("period", sa.String(length=7), nullable=False),
        sa.Column("occurred_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column(
            "recorded_at",
            sa.DateTime(timezone=True),
            server_default=sa.text("now()"),
            nullable=False,
        ),
        sa.CheckConstraint("food_kg > 0", name="ck_impact_event_food_kg"),
        sa.ForeignKeyConstraint(["conversion_factor_id"], ["conversion_factor.id"]),
        sa.PrimaryKeyConstraint("id"),
        sa.UniqueConstraint("source_event_id", name="uq_impact_event_source_event"),
        sa.UniqueConstraint("source_type", "source_id", name="uq_impact_event_source"),
    )
    op.create_index(
        "ix_impact_event_donor", "impact_event", ["donor_partner_id", "occurred_at"], unique=False
    )
    op.create_index("ix_impact_event_period", "impact_event", ["period"], unique=False)

    op.bulk_insert(
        factor,
        [
            {
                "id": uuid.uuid4(),
                "food_category": category,
                "meals_per_kg": meals,
                "co2e_per_kg": co2e,
                "version": "2026.1",
                "valid_from": datetime(2026, 1, 1, tzinfo=UTC),
                "source": source,
            }
            for category, meals, co2e, source in DEFAULT_FACTORS
        ],
    )


def downgrade() -> None:
    op.drop_index("ix_impact_event_period", table_name="impact_event")
    op.drop_index("ix_impact_event_donor", table_name="impact_event")
    op.drop_table("impact_event")
    op.drop_index("ix_report_period", table_name="report_export")
    op.drop_table("report_export")
    op.drop_table("impact_summary")
    op.drop_table("demand_forecast")
    op.drop_table("conversion_factor")
