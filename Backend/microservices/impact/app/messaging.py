"""RabbitMQ consumer.

Exchange  foodrescue.events (topic), shared by all the services
Queue     impact.events, bound to delivery.completed and basket.collected
Dead letters go to impact.events.dlq
"""

import asyncio
import logging

import aio_pika
from aio_pika.abc import AbstractIncomingMessage, AbstractRobustConnection
from pydantic import ValidationError

from app.config import get_settings
from app.database import SessionLocal
from app.schemas import BasketCollected, DeliveryCompleted
from app.services import events

log = logging.getLogger(__name__)

EXCHANGE = "foodrescue.events"
QUEUE = "impact.events"
DEAD_LETTER_QUEUE = "impact.events.dlq"
RETRY_SECONDS = 5

EVENTS = {
    "delivery.completed": (events.DELIVERY, DeliveryCompleted),
    "basket.collected": (events.BASKET, BasketCollected),
}

_connection: AbstractRobustConnection | None = None


def handle(routing_key: str, body: bytes) -> bool:
    source_type, schema = EVENTS[routing_key]
    operation = schema.model_validate_json(body)
    with SessionLocal() as db:
        return events.record(db, source_type, operation)


async def on_message(message: AbstractIncomingMessage) -> None:
    try:
        is_new = await asyncio.to_thread(handle, message.routing_key, message.body)
    except (ValidationError, KeyError) as exc:
        log.error("Rejected %s message: %s", message.routing_key, exc)
        await message.reject(requeue=False)
    except Exception:
        log.exception("Could not store %s, trying again", message.routing_key)
        await asyncio.sleep(RETRY_SECONDS)
        await message.nack(requeue=True)
    else:
        # Acknowledged after the commit: a crash before this line only causes a duplicate,
        # which the ledger ignores.
        await message.ack()
        log.info("%s %s", message.routing_key, "recorded" if is_new else "ignored (duplicate)")


async def consume() -> None:
    """Runs in the background, so the API starts even if RabbitMQ is not ready."""
    global _connection
    while True:
        try:
            _connection = await aio_pika.connect_robust(get_settings().rabbitmq_url)
            channel = await _connection.channel()
            await channel.set_qos(prefetch_count=10)
            exchange = await channel.declare_exchange(
                EXCHANGE, aio_pika.ExchangeType.TOPIC, durable=True
            )
            await channel.declare_queue(DEAD_LETTER_QUEUE, durable=True)
            queue = await channel.declare_queue(
                QUEUE,
                durable=True,
                arguments={
                    "x-dead-letter-exchange": "",
                    "x-dead-letter-routing-key": DEAD_LETTER_QUEUE,
                },
            )
            for routing_key in EVENTS:
                await queue.bind(exchange, routing_key)
            await queue.consume(on_message)
            log.info("Listening to %s", QUEUE)
            return
        except (aio_pika.exceptions.AMQPError, OSError) as exc:
            log.warning("RabbitMQ is not available (%s), trying again", exc)
            await asyncio.sleep(RETRY_SECONDS)


def is_connected() -> bool:
    return _connection is not None and _connection.connected.is_set()


async def close() -> None:
    if _connection:
        await _connection.close()
