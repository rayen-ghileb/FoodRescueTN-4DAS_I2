from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Query, Response

from app.models import ReportExport
from app.periods import Period
from app.repositories import reports as repository
from app.routers.common import Db, problems
from app.schemas import ReportRequest, ReportResponse
from app.security import admin_only
from app.services import reports

router = APIRouter(prefix="/api/impact/reports", tags=["Reports"], dependencies=[admin_only])


def to_response(report: ReportExport) -> ReportResponse:
    return ReportResponse(
        id=report.id,
        period=report.period,
        format=report.format,
        status=report.status,
        file_url=f"{router.prefix}/{report.id}/download",
        created_at=report.created_at,
    )


@router.get(
    "",
    response_model=list[ReportResponse],
    responses=problems(400, 403),
    summary="List the generated reports",
)
def find_reports(db: Db, period: Annotated[Period | None, Query(examples=["2026-12"])] = None):
    return [to_response(report) for report in repository.find_all(db, period)]


@router.post(
    "",
    response_model=ReportResponse,
    status_code=201,
    responses=problems(400, 403, 409),
    summary="Generate the report of a month",
)
def create_report(db: Db, request: ReportRequest, response: Response):
    report = reports.create(db, request)
    response.headers["Location"] = f"{router.prefix}/{report.id}"
    return to_response(report)


@router.get(
    "/{id}",
    response_model=ReportResponse,
    responses=problems(400, 403, 404),
    summary="Status of one report",
)
def get_report(db: Db, id: UUID):
    return to_response(reports.get(db, id))


@router.get(
    "/{id}/download",
    response_class=Response,
    summary="Download the CSV file",
    responses={200: {"content": {"text/csv": {}}}, **problems(400, 403, 404)},
)
def download_report(db: Db, id: UUID):
    report = reports.get(db, id)
    # The byte order mark lets Excel read the accents.
    return Response(
        report.content.encode("utf-8-sig"),
        media_type="text/csv",
        headers={"Content-Disposition": f'attachment; filename="impact-{report.period}.csv"'},
    )


@router.delete(
    "/{id}", status_code=204, responses=problems(400, 403, 404), summary="Delete a report"
)
def delete_report(db: Db, id: UUID) -> None:
    reports.delete(db, id)
