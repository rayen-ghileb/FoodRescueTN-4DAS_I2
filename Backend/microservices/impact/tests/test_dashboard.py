import httpx
import pytest

from app import discovery, partners
from tests.conftest import delivery, receive


@pytest.fixture
def history():
    receive(delivery(30, "Sfax", donorPartnerId=1, occurredAt="2026-09-05T08:00:00Z"))
    receive(delivery(10, "Sfax", donorPartnerId=2, occurredAt="2026-10-05T08:00:00Z"))
    receive(delivery(50, "Tunis", donorPartnerId=2, occurredAt="2026-10-06T08:00:00Z"))
    receive(delivery(99, "Tunis", occurredAt="2026-11-06T08:00:00Z"))


def test_empty_summary(admin):
    assert admin.get("/api/impact/summary").json() == {
        "savedKg": 0,
        "mealsEstimated": 0,
        "co2eAvoidedKg": 0,
        "operations": 0,
        "months": [],
    }


def test_summary_between_two_months(admin, history):
    body = admin.get("/api/impact/summary", params={"from": "2026-09", "to": "2026-10"}).json()
    assert body["savedKg"] == 90
    assert [(m["period"], m["savedKg"]) for m in body["months"]] == [
        ("2026-09", 30),
        ("2026-10", 60),
    ]


@pytest.mark.parametrize(
    "params", [{"from": "2026-13"}, {"to": "october"}, {"from": "2026-11", "to": "2026-10"}]
)
def test_invalid_months(admin, params):
    response = admin.get("/api/impact/summary", params=params)
    assert response.status_code == 400
    assert response.headers["content-type"] == "application/problem+json"


def test_governorates_are_sorted_by_kilograms(admin, history):
    body = admin.get("/api/impact/governorates").json()
    assert [(g["id"], g["savedKg"]) for g in body] == [("tunis", 149), ("sfax", 40)]


def test_one_governorate(admin, history):
    body = admin.get("/api/impact/governorates/sfax").json()
    assert (body["governorate"], body["savedKg"], len(body["months"])) == ("Sfax", 40, 2)


def test_governorate_without_data_is_zero_but_unknown_one_is_404(admin):
    assert admin.get("/api/impact/governorates/tozeur").json()["operations"] == 0
    response = admin.get("/api/impact/governorates/atlantis")
    assert response.status_code == 404
    assert response.json()["type"] == "/problems/not-found"


def test_leaderboard_ignores_operations_without_donor(admin, history):
    body = admin.get("/api/impact/leaderboard").json()
    assert [(d["rank"], d["donorPartnerId"], d["savedKg"]) for d in body] == [
        (1, "2", 60),
        (2, "1", 30),
    ]
    assert (
        admin.get("/api/impact/leaderboard?period=2026-09&limit=5").json()[0]["donorPartnerId"]
        == "1"
    )
    assert admin.get("/api/impact/leaderboard?limit=0").status_code == 400


def test_donor(admin, history):
    body = admin.get("/api/impact/donors/2").json()
    assert (body["savedKg"], body["operations"], body["donorName"]) == (60, 2, None)
    assert admin.get("/api/impact/donors/77").status_code == 404


def partner_registry(monkeypatch, answer):
    calls = []

    def handler(request):
        calls.append(request)
        return answer(request)

    real = httpx.Client
    monkeypatch.setattr(discovery, "instance_url", lambda _: "http://partner")
    monkeypatch.setattr(
        partners.httpx, "Client", lambda **kw: real(transport=httpx.MockTransport(handler), **kw)
    )
    return calls


def test_donor_names_come_from_partner_registry(admin, history, monkeypatch):
    def answer(request):
        if request.url.path.endswith("/1"):
            return httpx.Response(404)
        return httpx.Response(200, json={"id": 2, "name": "Boulangerie El Medina"})

    calls = partner_registry(monkeypatch, answer)
    names = [d["donorName"] for d in admin.get("/api/impact/leaderboard").json()]
    assert names == ["Boulangerie El Medina", None]
    assert calls[0].headers["Authorization"].startswith("Bearer ")


def test_leaderboard_still_works_when_partner_registry_is_down(admin, history, monkeypatch):
    def answer(request):
        raise httpx.ConnectError("refused")

    calls = partner_registry(monkeypatch, answer)
    response = admin.get("/api/impact/leaderboard")
    assert response.status_code == 200
    assert [d["donorName"] for d in response.json()] == [None, None]
    assert len(calls) == 1


def test_event_ledger_pages(admin, history):
    body = admin.get("/api/impact/events?size=3").json()
    assert (len(body["items"]), body["total"]) == (3, 4)
    assert body["items"][0]["foodKg"] == 99
    assert admin.get("/api/impact/events?size=3&page=1").json()["items"][0]["foodKg"] == 30
    assert admin.get("/api/impact/events?governorate=sfax&period=2026-10").json()["total"] == 1
    assert admin.get("/api/impact/events?governorate=atlantis").status_code == 400
