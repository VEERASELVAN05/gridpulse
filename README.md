# GridPulse: Real-Time Grid Telemetry Pipeline

GridPulse is a small microservices pipeline that simulates substation sensor data (voltage, current, frequency), streams it through Apache Kafka, stores it in PostgreSQL, raises alerts on anomalies, and serves the data over a REST API. It runs on Docker Compose and Kubernetes.

It is a small-scale version of the data ingestion and orchestration problem that utility platforms such as GE Vernova's GridOS solve.

![Architecture](docs/architecture.png)

## Architecture

```
simulator ──► Kafka: grid.readings ──┬──► ingestion-service ──► PostgreSQL (readings)
                                     │         │
                                     │         └─ invalid messages ──► Kafka: grid.readings.dlq
                                     │
                                     └──► alert-service ──► Kafka: grid.alerts
                                                  └──────► PostgreSQL (alerts)

api-service ──► reads PostgreSQL ──► REST API (/docs)
```

The services share no code and make no direct calls to each other. Kafka is the only link between them, and each service can be restarted or scaled on its own.

## Services

| Service | Language | Role |
|---|---|---|
| simulator | Python | Generates a reading per substation every second, with about 2% anomalies |
| ingestion-service | Java 17, Spring Boot | Validates readings, writes them to PostgreSQL, sends bad messages to the dead letter topic |
| alert-service | Python | Applies threshold rules, saves alerts and publishes them to `grid.alerts` |
| api-service | Python, FastAPI | Serves readings, alerts and stats over REST |

## Kafka topics

| Topic | Partitions | Key | Purpose |
|---|---|---|---|
| grid.readings | 3 | substation_id | Raw readings from the simulator |
| grid.alerts | 1 | substation_id | Alerts raised by alert-service |
| grid.readings.dlq | 1 | none | Messages that failed validation |

## Alert rules

| Alert | Rule |
|---|---|
| VOLTAGE_LOW | voltage below 10.45 kV |
| VOLTAGE_HIGH | voltage above 11.55 kV |
| FREQUENCY_DEVIATION | frequency outside 49.5 to 50.5 Hz |
| OVERLOAD | current above 400 A |

Nominal values are 11 kV (±5%) and 50 Hz.

## API endpoints

| Endpoint | Returns |
|---|---|
| `GET /health` | Service status |
| `GET /substations` | Known substations |
| `GET /readings/latest?substation_id=SS-003` | Latest reading per substation, or for one |
| `GET /readings?substation_id=&from=&to=&limit=` | Readings in a time window |
| `GET /alerts?status=active` | Active alerts |
| `GET /stats` | Reading counts per substation and alert totals |

Interactive docs are at http://localhost:8000/docs.

## Tech stack

Java 17, Spring Boot, Spring for Apache Kafka, Spring Data JPA, Python 3, FastAPI, Apache Kafka (KRaft mode), PostgreSQL 16, Docker, Docker Compose, Kubernetes (Minikube), GitHub Actions, JUnit, pytest.

## Quick start (Docker Compose)

Requirements: Docker Desktop with Compose.

```bash
git clone https://github.com/<VEERASELVAN05>/gridpulse.git
cd gridpulse
docker compose up --build
```

After about a minute:

- API docs: http://localhost:8000/docs
- Stats: http://localhost:8000/stats
- Ingestion health: http://localhost:8080/actuator/health

Stop everything with `docker compose down` (add `-v` to also delete the database volume).

## Running services locally (without containers)

Start the infrastructure only:

```bash
docker compose up -d kafka kafka-init postgres
```

The compose file publishes PostgreSQL on host port **55432**, so it does not clash with a local PostgreSQL on 5432. Local runs must use that port. Containers always use `postgres:5432` internally.

```bash
# simulator
cd simulator && pip install -r requirements.txt && python main.py

# ingestion-service (default DB URL points to localhost:55432)
cd ingestion-service && mvn spring-boot:run

# alert-service
cd alert-service && pip install -r requirements.txt
set DB_PORT=55432        # Windows cmd; use export DB_PORT=55432 on macOS/Linux
python main.py

# api-service
cd api-service && pip install -r requirements.txt
set DB_PORT=55432
uvicorn main:app --reload
```

## Kubernetes (Minikube)

> TODO: confirm these steps on your machine before keeping this section.

```bash
minikube start --cpus=4 --memory=6144
kubectl apply -f k8s/namespace.yaml
kubectl create configmap db-init --from-file=db/init.sql -n gridpulse
kubectl apply -f k8s/
kubectl get pods -n gridpulse
kubectl port-forward svc/api 8000:8000 -n gridpulse
```

Images are built into Minikube's Docker daemon (`minikube docker-env`) as `gridpulse/<service>:dev`. The deployments use ConfigMaps, Secrets, readiness and liveness probes, and resource requests and limits.

## Testing

```bash
# Java unit tests (validation logic)
cd ingestion-service && mvn test

# Python tests (alert rules, API handlers)
cd alert-service && python -m pytest
cd api-service && python -m pytest
```

## Design decisions

- **Why Kafka instead of REST calls between services:** services stay decoupled. If one is down, messages wait in Kafka instead of being lost, and each consumer group reads the full stream independently.
- **Keyed by `substation_id`:** all readings from one substation go to the same partition, so they stay in order. Three partitions allow up to three ingestion replicas to read in parallel.
- **At-least-once delivery with idempotent writes:** offsets are committed only after the database write succeeds. A unique `reading_id` with `ON CONFLICT DO NOTHING` means a replay cannot create duplicates. Alerts are protected the same way with `UNIQUE (reading_id, alert_type)`.
- **Retry instead of skip:** if PostgreSQL is down, ingestion retries the same batch and does not commit offsets, so no readings are lost.
- **Dead letter topic:** malformed messages go to `grid.readings.dlq` with an error header, so one bad message does not block the stream.
- **Shared database:** ingestion, alert and API services share one PostgreSQL to keep the project small. In production each service would own its data.

## Failure demo

> TODO: run these and replace each line with what you observed.

1. Delete an ingestion pod (`kubectl delete pod -l app=ingestion -n gridpulse`). Kubernetes restarts it and data keeps flowing.
2. Scale ingestion to 3 replicas and show each pod taking a different partition.
3. Stop PostgreSQL for 30 seconds. Ingestion stops committing offsets and resumes with no lost readings.
4. Send a malformed message and see it in `grid.readings.dlq`.

## Project structure

```
gridpulse/
├── simulator/
├── ingestion-service/
├── alert-service/
├── api-service/
├── db/init.sql
├── docker-compose.yml
├── k8s/
├── .github/workflows/ci.yml
├── docs/architecture.png
└── README.md
```

## Known limitations and next steps

- Single Kafka broker with no replication
- No authentication on the API
- JSON messages without a schema registry
- Next steps: Prometheus and Grafana for consumer lag, Avro with a schema registry, a Horizontal Pod Autoscaler, a Helm chart