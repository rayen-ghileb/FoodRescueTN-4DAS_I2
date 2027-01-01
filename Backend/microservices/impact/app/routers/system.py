from fastapi import APIRouter, Response
from sqlalchemy import text
from sqlalchemy.exc import SQLAlchemyError

from app import messaging
from app.config import get_settings
from app.database import SessionLocal

router = APIRouter()


@router.get("/api/impact/hello", tags=["Test"], summary="Shows which instance answered")
def hello() -> dict[str, str]:
    return {
        "message": "Hello from the Impact Analytics service",
        "instance": get_settings().instance_id,
    }


# Same paths as Spring Boot Actuator, so Eureka and the monitoring treat all services alike.
@router.get("/actuator/health", include_in_schema=False)
def health(response: Response) -> dict:
    try:
        with SessionLocal() as db:
            db.execute(text("SELECT 1"))
        database = "UP"
    except SQLAlchemyError:
        database = "DOWN"
        response.status_code = 503

    components = {"db": {"status": database}}
    if get_settings().rabbitmq_enabled:
        # Does not change the global status: the dashboard still works without RabbitMQ.
        components["rabbit"] = {"status": "UP" if messaging.is_connected() else "DOWN"}
    return {"status": database, "components": components}


@router.get("/actuator/info", include_in_schema=False)
def info() -> dict:
    return {"app": {"name": "impact", "framework": "FastAPI"}}
