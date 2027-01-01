FROM python:3.12-slim
WORKDIR /service
ENV PYTHONUNBUFFERED=1 PYTHONDONTWRITEBYTECODE=1 BIND_ADDRESS=0.0.0.0

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY alembic.ini .
COPY migrations ./migrations
COPY app ./app

RUN useradd --system --uid 1001 impact
USER impact
EXPOSE 8084
# The service registers in Eureka with the address of its container.
CMD ["sh", "-c", "export SERVICE_IP=${SERVICE_IP:-$(hostname -i | cut -d' ' -f1)}; exec python -m app"]
