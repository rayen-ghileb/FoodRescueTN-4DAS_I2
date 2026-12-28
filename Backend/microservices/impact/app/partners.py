"""Reads donor names from Partner Registry. The figures never depend on this call."""

import logging

import httpx

from app import discovery
from app.config import get_settings

log = logging.getLogger(__name__)


def find_names(partner_ids: list[str], authorization: str | None) -> dict[str, str]:
    settings = get_settings()
    url = discovery.instance_url(settings.partner_service_id) if partner_ids else None
    if url is None:
        return {}

    names = {}
    headers = {"Authorization": authorization} if authorization else {}
    try:
        with httpx.Client(
            base_url=url, headers=headers, timeout=settings.partner_timeout_seconds
        ) as client:
            for partner_id in partner_ids:
                response = client.get(f"/api/partners/{partner_id}")
                if response.status_code >= 500:
                    break
                if response.is_success:
                    names[partner_id] = response.json()["name"]
    except (httpx.HTTPError, ValueError, KeyError) as exc:
        # Service stopped: do not wait for a timeout on each remaining donor.
        log.warning("Partner Registry did not answer: %s", exc)
    return names
