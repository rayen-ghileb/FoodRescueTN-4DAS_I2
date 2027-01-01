import csv
import io
from uuid import UUID

from sqlalchemy.orm import Session

from app.errors import BadRequest, Conflict, NotFound
from app.models import ReportExport
from app.periods import current_period, now
from app.repositories import reports, summaries
from app.schemas import ReportRequest


def create(db: Session, request: ReportRequest) -> ReportExport:
    if request.period > current_period():
        raise BadRequest("period must not be in the future")
    rows = summaries.by_governorate(db, request.period, request.period)
    if not rows:
        raise Conflict(f"No completed operation was recorded in {request.period}")
    report = ReportExport(
        period=request.period,
        format=request.format,
        status="READY",
        content=_to_csv(request.period, rows),
        created_at=now(),
    )
    db.add(report)
    db.commit()
    return report


def get(db: Session, report_id: UUID) -> ReportExport:
    report = reports.find(db, report_id)
    if report is None:
        raise NotFound(f"Report {report_id} does not exist")
    return report


def delete(db: Session, report_id: UUID) -> None:
    db.delete(get(db, report_id))
    db.commit()


def _to_csv(period: str, rows) -> str:
    out = io.StringIO()
    writer = csv.writer(out)
    writer.writerow(
        ["period", "governorate", "operations", "savedKg", "mealsEstimated", "co2eAvoidedKg"]
    )
    for row in rows:
        writer.writerow(
            [
                period,
                row.governorate,
                row.operations,
                row.saved_kg,
                round(row.meals_estimated),
                row.co2e_avoided_kg,
            ]
        )
    writer.writerow(
        [
            period,
            "TOTAL",
            sum(r.operations for r in rows),
            sum(r.saved_kg for r in rows),
            round(sum(r.meals_estimated for r in rows)),
            sum(r.co2e_avoided_kg for r in rows),
        ]
    )
    return out.getvalue()
