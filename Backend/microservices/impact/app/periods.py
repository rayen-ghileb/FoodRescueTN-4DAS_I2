from datetime import UTC, datetime
from typing import Annotated
from zoneinfo import ZoneInfo

from pydantic import StringConstraints

# "2026-12": months are cut at midnight in Tunisia, not in UTC.
TUNIS = ZoneInfo("Africa/Tunis")
Period = Annotated[str, StringConstraints(pattern=r"^20\d{2}-(0[1-9]|1[0-2])$")]


def now() -> datetime:
    return datetime.now(UTC)


def period_of(moment: datetime) -> str:
    return moment.astimezone(TUNIS).strftime("%Y-%m")


def current_period() -> str:
    return period_of(now())


def to_index(period: str) -> int:
    year, month = period.split("-")
    return int(year) * 12 + int(month) - 1


def from_index(index: int) -> str:
    return f"{index // 12}-{index % 12 + 1:02d}"
