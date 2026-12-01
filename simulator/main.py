import json
import os
import random
import time
import uuid
from datetime import datetime, timezone

from confluent_kafka import Producer

BOOTSTRAP = os.getenv("KAFKA_BOOTSTRAP", "localhost:9092")
NUM_SUBSTATIONS = int(os.getenv("NUM_SUBSTATIONS", "8"))
INTERVAL = float(os.getenv("INTERVAL_SECONDS", "1"))
ANOMALY_RATE = float(os.getenv("ANOMALY_RATE", "0.02"))
TOPIC = "grid.readings"

NOMINAL_V = 11.0
NOMINAL_F = 50.0

substations = [f"SS-{i:03d}" for i in range(1, NUM_SUBSTATIONS + 1)]
base_current = {s: random.uniform(200, 300) for s in substations}


def make_reading(sub: str) -> dict:
    v = random.gauss(NOMINAL_V, 0.08)
    f = random.gauss(NOMINAL_F, 0.05)
    i = random.gauss(base_current[sub], 8)

    if random.random() < ANOMALY_RATE:
        kind = random.choice(["sag", "spike", "freq", "overload"])
        if kind == "sag":
            v = random.uniform(9.5, 10.3)
        elif kind == "spike":
            v = random.uniform(11.7, 12.5)
        elif kind == "freq":
            f = random.choice([random.uniform(48.5, 49.3), random.uniform(50.7, 51.5)])
        else:
            i = random.uniform(420, 520)

    return {
        "reading_id": str(uuid.uuid4()),
        "substation_id": sub,
        "timestamp": datetime.now(timezone.utc).isoformat(timespec="seconds").replace("+00:00", "Z"),
        "voltage_kv": round(v, 3),
        "current_a": round(i, 2),
        "frequency_hz": round(f, 3),
    }


def on_delivery(err, msg):
    if err:
        print(f"delivery failed: {err}", flush=True)


def main():
    producer = Producer({"bootstrap.servers": BOOTSTRAP, "acks": "all", "enable.idempotence": True})
    print(f"simulator started: {NUM_SUBSTATIONS} substations -> {BOOTSTRAP}", flush=True)
    while True:
        for sub in substations:
            r = make_reading(sub)
            producer.produce(TOPIC, key=sub, value=json.dumps(r), on_delivery=on_delivery)
        producer.poll(0)
        time.sleep(INTERVAL)


if __name__ == "__main__":
    main()