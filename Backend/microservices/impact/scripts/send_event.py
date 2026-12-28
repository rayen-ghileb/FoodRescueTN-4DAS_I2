"""Publishes an event like Matching & Pickup or Surprise Basket would.

python scripts/send_event.py delivery 12.5 Sfax --donor 1 --category BAKERY
python scripts/send_event.py basket 2 Tunis --date 2026-11-15
"""

import argparse
import asyncio
import json
import sys
import uuid
from datetime import UTC, datetime
from pathlib import Path

import aio_pika

sys.path.insert(0, str(Path(__file__).parent.parent))
from app.config import get_settings
from app.messaging import EXCHANGE

KINDS = {"delivery": ("delivery.completed", "pickupId"), "basket": ("basket.collected", "orderId")}


async def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("kind", choices=KINDS)
    parser.add_argument("kg", type=float)
    parser.add_argument("governorate")
    parser.add_argument("--donor", help="partner id")
    parser.add_argument("--category")
    parser.add_argument("--date", help="YYYY-MM-DD, default now")
    parser.add_argument("--repeat", type=int, default=1, help="send the same event several times")
    args = parser.parse_args()

    routing_key, id_field = KINDS[args.kind]
    event = {
        "eventId": str(uuid.uuid4()),
        id_field: str(uuid.uuid4()),
        "foodKg": args.kg,
        "governorate": args.governorate,
        "donorPartnerId": args.donor,
        "foodCategory": args.category,
        "occurredAt": f"{args.date}T10:00:00Z" if args.date else datetime.now(UTC).isoformat(),
    }
    connection = await aio_pika.connect(get_settings().rabbitmq_url)
    async with connection:
        channel = await connection.channel()
        exchange = await channel.declare_exchange(
            EXCHANGE, aio_pika.ExchangeType.TOPIC, durable=True
        )
        for _ in range(args.repeat):
            await exchange.publish(
                aio_pika.Message(
                    json.dumps(event).encode(),
                    content_type="application/json",
                    delivery_mode=aio_pika.DeliveryMode.PERSISTENT,
                ),
                routing_key,
            )
    print(f"{routing_key} {json.dumps(event)}")


asyncio.run(main())
