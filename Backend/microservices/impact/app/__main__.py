"""python -m app : updates the database, then starts the API."""

from pathlib import Path

import uvicorn
from alembic import command
from alembic.config import Config

from app.config import get_settings

if __name__ == "__main__":
    command.upgrade(Config(Path(__file__).parent.parent / "alembic.ini"), "head")
    settings = get_settings()
    uvicorn.run("app.main:app", host=settings.bind_address, port=settings.server_port)
