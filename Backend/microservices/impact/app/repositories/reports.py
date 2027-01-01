from uuid import UUID

from sqlalchemy import select
from sqlalchemy.orm import Session, defer

from app.models import ReportExport


def find_all(db: Session, period: str | None):
    query = select(ReportExport).options(defer(ReportExport.content))
    if period:
        query = query.where(ReportExport.period == period)
    return db.scalars(query.order_by(ReportExport.created_at.desc())).all()


def find(db: Session, report_id: UUID) -> ReportExport | None:
    return db.get(ReportExport, report_id)
