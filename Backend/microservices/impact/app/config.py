from functools import lru_cache

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", extra="ignore")

    server_port: int = 8084
    bind_address: str = "127.0.0.1"
    service_ip: str = "127.0.0.1"

    database_url: str = (
        "postgresql+psycopg://foodrescue_impact:impact_local_dev@localhost:5540/impact_db"
    )

    eureka_enabled: bool = True
    eureka_server_url: str = "http://localhost:8761/eureka/"
    eureka_renewal_seconds: int = 30

    rabbitmq_enabled: bool = True
    rabbitmq_url: str = "amqp://foodrescue:foodrescue@localhost:5672/"

    security_enabled: bool = True
    keycloak_issuer_uri: str = "http://localhost:8180/realms/foodrescue"
    # Only needed when the keys are not reachable through the issuer URL (Docker network).
    keycloak_jwk_set_uri: str | None = None

    partner_service_id: str = "PARTNER-SERVICE"
    partner_timeout_seconds: float = 2.0

    @property
    def jwk_set_uri(self) -> str:
        return (
            self.keycloak_jwk_set_uri or f"{self.keycloak_issuer_uri}/protocol/openid-connect/certs"
        )

    @property
    def instance_id(self) -> str:
        return f"impact:{self.service_ip}:{self.server_port}"


@lru_cache
def get_settings() -> Settings:
    return Settings()
