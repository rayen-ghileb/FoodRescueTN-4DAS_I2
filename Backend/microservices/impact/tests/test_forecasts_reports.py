import csv
import io
import math

import pytest

from app.periods import current_period, from_index, to_index
from app.services.forecasts import predict
from tests.conftest import delivery, receive


def month(offset: int) -> str:
    return from_index(to_index(current_period()) + offset)


def test_prediction_follows_the_trend():
    assert predict([10, 20, 30, 40], 0, 1) == (pytest.approx(50), "trend-1")
    assert predict([10, 20, 30, 40], 0, 3)[0] == pytest.approx(70)


def test_prediction_is_never_negative():
    assert predict([30, 20, 10], 0, 6)[0] == 0


def test_short_history_uses_the_average():
    assert predict([10, 30], 0, 4) == (20, "average-1")


def test_two_years_of_history_add_the_season():
    def kg(m):
        return 100 + 2 * m + 40 * math.sin(2 * math.pi * m / 12)

    # history from April (index 3) to the third following March, then 4 months ahead: July
    expected, model = predict([kg(m) for m in range(3, 39)], 3, 4)
    assert (expected, model) == (pytest.approx(kg(42)), "trend-season-1")


def test_forecast_is_computed_then_read(admin):
    for offset, kg in ((-4, 10), (-3, 20), (-2, 30), (-1, 40), (0, 500)):
        receive(delivery(kg, "Sfax", occurredAt=f"{month(offset)}-01T00:30:00Z"))
    receive(delivery(5, None, occurredAt=f"{month(-1)}-02T00:30:00Z"))

    assert admin.get("/api/impact/forecast", params={"month": month(1)}).json()["items"] == []
    created = admin.post("/api/impact/forecast", json={"month": month(1)})
    assert created.status_code == 200
    # the unfinished current month and the unknown governorate are left out
    [item] = created.json()["items"]
    assert (item["governorate"], item["monthsOfHistory"]) == ("Sfax", 4)
    assert item["expectedDemandKg"] == pytest.approx(60)

    admin.post("/api/impact/forecast", json={"month": month(1)})
    assert len(admin.get("/api/impact/forecast", params={"month": month(1)}).json()["items"]) == 1


def test_forecast_month_is_checked(admin):
    assert admin.post("/api/impact/forecast", json={"month": month(-1)}).status_code == 400
    assert admin.post("/api/impact/forecast", json={"month": month(7)}).status_code == 400
    assert admin.get("/api/impact/forecast").status_code == 400
    assert admin.get("/api/impact/forecast?month=2026-00").status_code == 400


def test_report(admin):
    receive(delivery(10, "Béja"))
    receive(delivery(2.5, "Sfax"))
    created = admin.post("/api/impact/reports", json={"period": "2026-11"})
    assert created.status_code == 201
    report = created.json()
    assert report["status"] == "READY"
    assert admin.get(created.headers["Location"]).json() == report
    assert admin.get("/api/impact/reports?period=2026-11").json() == [report]
    assert admin.get("/api/impact/reports?period=2026-10").json() == []

    file = admin.get(report["fileUrl"])
    assert file.headers["content-type"].startswith("text/csv")
    rows = list(csv.DictReader(io.StringIO(file.content.decode("utf-8-sig"))))
    assert [r["governorate"] for r in rows] == ["Béja", "Sfax", "TOTAL"]
    assert float(rows[-1]["savedKg"]) == 12.5

    assert admin.delete(created.headers["Location"]).status_code == 204
    assert admin.get(report["fileUrl"]).status_code == 404


def test_report_rules(admin):
    assert admin.post("/api/impact/reports", json={"period": "2026-11"}).status_code == 409
    assert admin.post("/api/impact/reports", json={"period": "2099-01"}).status_code == 400
    bad = {"period": "2026-11", "format": "DOCX"}
    assert admin.post("/api/impact/reports", json=bad).status_code == 400
