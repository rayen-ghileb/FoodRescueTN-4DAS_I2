"""Eureka: registers this service and finds the instances of the others."""

import random

from py_eureka_client.eureka_client import EurekaClient

from app.config import get_settings

_client: EurekaClient | None = None


async def start() -> None:
    global _client
    settings = get_settings()
    if not settings.eureka_enabled:
        return
    base_url = f"http://{settings.service_ip}:{settings.server_port}"
    _client = EurekaClient(
        eureka_server=settings.eureka_server_url,
        app_name="IMPACT",
        instance_id=settings.instance_id,
        instance_host=settings.service_ip,
        instance_ip=settings.service_ip,
        instance_port=settings.server_port,
        renewal_interval_in_secs=settings.eureka_renewal_seconds,
        duration_in_secs=3 * settings.eureka_renewal_seconds,
        home_page_url=f"{base_url}/docs",
        status_page_url=f"{base_url}/actuator/info",
        health_check_url=f"{base_url}/actuator/health",
    )
    # If Eureka is down the client registers again at the next heartbeat.
    await _client.start()


async def stop() -> None:
    if _client:
        await _client.stop()


def instance_url(service_id: str) -> str | None:
    """Base URL of one running instance, chosen at random."""
    if _client is None or _client.applications is None:
        return None
    instances = _client.applications.get_application(service_id).up_instances
    if not instances:
        return None
    instance = random.choice(instances)
    return f"http://{instance.ipAddr}:{instance.port.port}"
