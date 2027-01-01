import uuid

import pytest

from tests.conftest import delivery, receive

URL = "/api/impact/conversion-factors"
FRUIT = {"foodCategory": "fruit", "version": "1", "mealsPerKg": 2, "co2ePerKg": 0.7}


def default_factor(admin):
    return admin.get(URL, params={"category": "other"}).json()[0]


def test_create_read_update_delete(admin):
    created = admin.post(URL, json=FRUIT)
    assert created.status_code == 201
    assert created.json()["foodCategory"] == "FRUIT"
    location = created.headers["Location"]
    assert admin.get(location).json() == created.json()

    changed = admin.put(location, json={"mealsPerKg": 1.5, "co2ePerKg": 0.9})
    assert (changed.status_code, changed.json()["mealsPerKg"]) == (200, 1.5)

    assert admin.delete(location).status_code == 204
    assert admin.get(location).status_code == 404


def test_duplicate_version(admin):
    admin.post(URL, json=FRUIT)
    response = admin.post(URL, json=FRUIT)
    assert response.status_code == 409
    assert response.json()["title"] == "Business rule violated"


@pytest.mark.parametrize(
    "change, field",
    [
        ({"mealsPerKg": -1}, "mealsPerKg"),
        ({"co2ePerKg": "x"}, "co2ePerKg"),
        ({"version": "  "}, "version"),
        ({"foodCategory": ""}, "foodCategory"),
    ],
)
def test_validation(admin, change, field):
    response = admin.post(URL, json={**FRUIT, **change})
    assert response.status_code == 400
    assert field in response.json()["errors"]


def test_used_factor_cannot_change(admin):
    receive(delivery())
    url = f"{URL}/{default_factor(admin)['id']}"
    assert admin.put(url, json={"mealsPerKg": 9, "co2ePerKg": 9}).status_code == 409
    assert admin.delete(url).status_code == 409


def test_default_category_always_keeps_a_factor(admin):
    url = f"{URL}/{default_factor(admin)['id']}"
    assert admin.delete(url).status_code == 409
    later = {"mealsPerKg": 2, "co2ePerKg": 2.5, "validFrom": "2999-01-01T00:00:00Z"}
    assert admin.put(url, json=later).status_code == 409
    assert default_factor(admin)["validFrom"].startswith("2026-01-01")


def test_unknown_or_malformed_id(admin):
    assert admin.get(f"{URL}/{uuid.uuid4()}").status_code == 404
    assert admin.get(f"{URL}/12").status_code == 400
