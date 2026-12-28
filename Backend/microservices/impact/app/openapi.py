from fastapi import FastAPI
from fastapi.openapi.utils import get_openapi

from app.schemas import Problem


def use_problem_details(app: FastAPI) -> None:
    """FastAPI documents its own 422 errors; this service answers 400 with a Problem body."""

    def openapi() -> dict:
        if app.openapi_schema:
            return app.openapi_schema
        document = get_openapi(
            title=app.title, version=app.version, description=app.description, routes=app.routes
        )
        for path in document["paths"].values():
            for operation in path.values():
                operation["responses"].pop("422", None)
        schemas = document["components"]["schemas"]
        for unused in ("HTTPValidationError", "ValidationError"):
            schemas.pop(unused, None)
        schemas["Problem"] = Problem.model_json_schema()
        app.openapi_schema = document
        return document

    app.openapi = openapi
