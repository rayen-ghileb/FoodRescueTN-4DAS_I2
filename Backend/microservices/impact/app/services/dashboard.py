from collections.abc import Sequence
from decimal import Decimal

from sqlalchemy.orm import Session

from app import governorates, partners
from app.errors import BadRequest, NotFound
from app.repositories import events, summaries

FIELDS = ("saved_kg", "meals_estimated", "co2e_avoided_kg", "operations")


def _with_total(months: Sequence) -> dict:
    total = {field: sum((getattr(m, field) for m in months), Decimal(0)) for field in FIELDS}
    return {**total, "months": months}


def _check_range(first: str | None, last: str | None) -> None:
    if first and last and first > last:
        raise BadRequest("'from' must not be after 'to'")


def summary(db: Session, first: str | None, last: str | None) -> dict:
    _check_range(first, last)
    return _with_total(summaries.by_month(db, first, last))


def all_governorates(db: Session, first: str | None, last: str | None) -> list[dict]:
    _check_range(first, last)
    return [
        {"id": governorates.slug(row.governorate), **row._mapping}
        for row in summaries.by_governorate(db, first, last)
    ]


def governorate(db: Session, governorate_id: str, first: str | None, last: str | None) -> dict:
    _check_range(first, last)
    name = governorates.find(governorate_id)
    if name is None:
        raise NotFound(f"Governorate '{governorate_id}' does not exist")
    months = summaries.by_month(db, first, last, name)
    return {"id": governorates.slug(name), "governorate": name, **_with_total(months)}


def donor(db: Session, donor_partner_id: str, authorization: str | None) -> dict:
    months = events.donor_months(db, donor_partner_id)
    if not months:
        raise NotFound(f"No completed donation for partner '{donor_partner_id}'")
    names = partners.find_names([donor_partner_id], authorization)
    return {
        "donor_partner_id": donor_partner_id,
        "donor_name": names.get(donor_partner_id),
        **_with_total(months),
    }


def leaderboard(
    db: Session, period: str | None, limit: int, authorization: str | None
) -> list[dict]:
    rows = events.leaderboard(db, period, limit)
    names = partners.find_names([row.donor_partner_id for row in rows], authorization)
    return [
        {"rank": rank, "donor_name": names.get(row.donor_partner_id), **row._mapping}
        for rank, row in enumerate(rows, start=1)
    ]
