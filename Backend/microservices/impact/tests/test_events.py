import asyncio
import uuid
from concurrent.futures import ThreadPoolExecutor

import pytest
from pydantic import ValidationError

from app import messaging
from tests.conftest import basket, delivery, receive


def totals(admin, path="/api/impact/summary"):
    body = admin.get(path).json()
    return body["savedKg"], body["mealsEstimated"], body["co2eAvoidedKg"], body["operations"]


def test_delivery_and_basket_are_converted_and_added(admin):
    assert receive(delivery(10))
    assert receive(basket(2.5))
    # default factor: 2 meals and 2.5 kg CO2e per kg
    assert totals(admin) == (12.5, 25, 31.25, 2)


def test_same_event_delivered_twice_is_counted_once(admin):
    event = delivery(10)
    assert receive(event) is True
    assert receive(event) is False
    assert totals(admin)[0] == 10


def test_same_pickup_with_another_event_id_is_counted_once(admin):
    event = delivery(10)
    receive(event)
    assert receive({**event, "eventId": str(uuid.uuid4())}) is False
    assert totals(admin)[3] == 1


def test_events_received_at_the_same_time_are_all_added(admin):
    events = [delivery(1) for _ in range(40)]
    with ThreadPoolExecutor(8) as pool:
        results = list(pool.map(receive, events + events))
    assert sum(results) == 40
    assert totals(admin) == (40, 80, 100, 40)


def test_category_factor_is_used_and_unknown_category_uses_default(admin):
    receive(delivery(10, foodCategory="bakery"))
    assert totals(admin)[2] == 16
    receive(delivery(10, foodCategory="Pizza"))
    assert totals(admin)[2] == 41


def test_new_factor_version_does_not_change_past_events(admin):
    receive(delivery(10))
    created = admin.post(
        "/api/impact/conversion-factors",
        json={"foodCategory": "other", "version": "2027.1", "mealsPerKg": 3, "co2ePerKg": 1},
    )
    assert created.status_code == 201
    receive(delivery(10))
    assert totals(admin) == (20, 50, 35, 2)


def test_month_is_the_month_in_tunisia(admin):
    receive(delivery(1, occurredAt="2026-10-31T23:30:00Z"))  # 1 November, 00:30 in Tunis
    receive(delivery(1, occurredAt="2026-10-31T23:30:00"))  # no offset: local time
    months = admin.get("/api/impact/summary").json()["months"]
    assert [m["period"] for m in months] == ["2026-10", "2026-11"]


@pytest.mark.parametrize(
    "sent, stored",
    [
        ("béja", "Béja"),
        ("BEJA", "Béja"),
        ("sidi bouzid", "Sidi Bouzid"),
        ("Kef", "Le Kef"),
        ("Paris", "Unknown"),
        (None, "Unknown"),
    ],
)
def test_governorate_names_are_normalised(admin, sent, stored):
    receive(delivery(governorate=sent))
    assert admin.get("/api/impact/governorates").json()[0]["governorate"] == stored


@pytest.mark.parametrize(
    "change",
    [
        {"foodKg": 0},
        {"foodKg": -1},
        {"foodKg": None},
        {"eventId": "abc"},
        {"pickupId": None},
        {"occurredAt": "2999-01-01T00:00:00Z"},
    ],
)
def test_invalid_event_is_refused(admin, change):
    with pytest.raises(ValidationError):
        receive({**delivery(), **change})
    assert totals(admin)[3] == 0


class FakeMessage:
    routing_key = "delivery.completed"

    def __init__(self, body: bytes):
        self.body = body
        self.outcome = None

    async def ack(self):
        self.outcome = "ack"

    async def reject(self, requeue):
        self.outcome = f"reject requeue={requeue}"

    async def nack(self, requeue):
        self.outcome = f"nack requeue={requeue}"


def test_unreadable_message_goes_to_the_dead_letter_queue():
    message = FakeMessage(b"not json")
    asyncio.run(messaging.on_message(message))
    assert message.outcome == "reject requeue=False"


def test_message_is_kept_when_the_database_fails(monkeypatch):
    def fail(*_):
        raise ConnectionError("database down")

    monkeypatch.setattr(messaging, "handle", fail)
    monkeypatch.setattr(messaging, "RETRY_SECONDS", 0)
    message = FakeMessage(b"{}")
    asyncio.run(messaging.on_message(message))
    assert message.outcome == "nack requeue=True"
