from alembic import context
from sqlalchemy import text

from app import models  # noqa: F401  (registers the tables)
from app.database import Base, engine

LOCK_ID = 8084

with engine.connect() as connection:
    context.configure(connection=connection, target_metadata=Base.metadata)
    with context.begin_transaction():
        # Two instances may start together: the second one waits here.
        connection.execute(text(f"SELECT pg_advisory_xact_lock({LOCK_ID})"))
        context.run_migrations()
