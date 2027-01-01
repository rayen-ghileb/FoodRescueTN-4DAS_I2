import asyncio
import logging
from contextlib import asynccontextmanager, suppress

from fastapi import FastAPI

from app import discovery, messaging
from app.config import get_settings
from app.errors import register_error_handlers
from app.openapi import use_problem_details
from app.routers import dashboard, events, factors, forecasts, reports, system

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s - %(message)s")
logging.getLogger("httpx").setLevel(logging.WARNING)


@asynccontextmanager
async def lifespan(app: FastAPI):
    consumer = asyncio.create_task(messaging.consume()) if get_settings().rabbitmq_enabled else None
    await discovery.start()
    yield
    await discovery.stop()
    if consumer:
        consumer.cancel()
        with suppress(asyncio.CancelledError):
            await consumer
        await messaging.close()


app = FastAPI(
    title="Impact Analytics API",
    version="1.0.0",
    description="Kilograms of food saved, meals and CO2e avoided by the FoodRescue TN platform.",
    # Same path as springdoc: the Gateway reads every service at /v3/api-docs.
    openapi_url="/v3/api-docs",
    lifespan=lifespan,
)
register_error_handlers(app)
for module in (dashboard, events, factors, forecasts, reports, system):
    app.include_router(module.router)
use_problem_details(app)
