"""Expected quantity of rescued food per governorate, from the months already completed."""

from decimal import Decimal

import numpy as np
from sqlalchemy.orm import Session

from app import governorates
from app.errors import BadRequest
from app.periods import current_period, from_index, now, to_index
from app.repositories import forecasts, summaries

MAX_MONTHS_AHEAD = 6
MIN_MONTHS_FOR_TREND = 3
MIN_MONTHS_FOR_SEASONS = 24


def predict(history: list[float], first_month: int, steps_ahead: int) -> tuple[float, str]:
    """history[0] is the month `first_month`; steps_ahead=1 is the month after the last one."""
    values = np.array(history, dtype=float)
    if len(values) < MIN_MONTHS_FOR_TREND:
        return float(values.mean()), "average-1"

    x = np.arange(len(values))
    target = len(values) - 1 + steps_ahead

    if len(values) >= MIN_MONTHS_FOR_SEASONS:
        # One level per calendar month plus a common trend, fitted together (least squares).
        months = np.eye(12)[(first_month + x) % 12]
        solution = np.linalg.lstsq(np.column_stack([months, x]), values, rcond=None)[0]
        expected = solution[(first_month + target) % 12] + solution[12] * target
        model = "trend-season-1"
    else:
        slope, intercept = np.polyfit(x, values, 1)
        expected = slope * target + intercept
        model = "trend-1"

    return max(0.0, float(expected)), model


def generate(db: Session, month: str) -> None:
    current = to_index(current_period())
    ahead = to_index(month) - current
    if not 0 <= ahead <= MAX_MONTHS_AHEAD:
        raise BadRequest(
            f"month must be between {from_index(current)} and "
            f"{from_index(current + MAX_MONTHS_AHEAD)}"
        )

    history: dict[str, dict[int, float]] = {}
    for row in summaries.monthly_kg(db, before=from_index(current)):
        if row.governorate != governorates.UNKNOWN:
            history.setdefault(row.governorate, {})[to_index(row.period)] = float(row.saved_kg)

    generated_at = now()
    for governorate, by_month in history.items():
        first = min(by_month)
        # A month without any event really is a month with 0 kg.
        values = [by_month.get(index, 0.0) for index in range(first, current)]
        expected, model = predict(values, first, ahead + 1)
        forecasts.save(
            db,
            governorate,
            month,
            Decimal(str(round(expected, 3))),
            model,
            len(values),
            generated_at,
        )
    db.commit()


def find(db: Session, month: str) -> dict:
    items = forecasts.find_by_month(db, month)
    total = sum((item.expected_demand_kg for item in items), Decimal(0))
    return {"month": month, "total_expected_kg": total, "items": items}
