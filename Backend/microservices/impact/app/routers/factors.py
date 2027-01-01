from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Query, Response

from app.repositories import factors as repository
from app.routers.common import Db, problems
from app.schemas import FactorCreate, FactorResponse, FactorUpdate
from app.security import admin_only
from app.services import factors

router = APIRouter(
    prefix="/api/impact/conversion-factors",
    tags=["Conversion factors"],
    dependencies=[admin_only],
)


@router.get(
    "",
    response_model=list[FactorResponse],
    responses=problems(403),
    summary="List the factors and their versions",
)
def find_factors(db: Db, category: Annotated[str | None, Query(examples=["BAKERY"])] = None):
    return repository.find_all(db, category.strip().upper() if category else None)


@router.get(
    "/{id}",
    response_model=FactorResponse,
    responses=problems(400, 403, 404),
    summary="Read one factor",
)
def get_factor(db: Db, id: UUID):
    return factors.get(db, id)


@router.post(
    "",
    response_model=FactorResponse,
    status_code=201,
    responses=problems(400, 403, 409),
    summary="Add a category or a new version",
)
def create_factor(db: Db, request: FactorCreate, response: Response):
    factor = factors.create(db, request)
    response.headers["Location"] = f"{router.prefix}/{factor.id}"
    return factor


@router.put(
    "/{id}",
    response_model=FactorResponse,
    responses=problems(400, 403, 404, 409),
    summary="Correct a factor that no event has used yet",
)
def update_factor(db: Db, id: UUID, request: FactorUpdate):
    return factors.update(db, id, request)


@router.delete(
    "/{id}",
    status_code=204,
    responses=problems(400, 403, 404, 409),
    summary="Delete a factor that no event has used yet",
)
def delete_factor(db: Db, id: UUID) -> None:
    factors.delete(db, id)
