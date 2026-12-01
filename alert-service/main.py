import json
import os
import time

import psycopg2
from confluent_kafka import Consumer, Producer

from rules import evaluate

BOOTSTRAP = os.getenv("KAFKA_BOOTSTRAP", "localhost:9092")
DB = {
    "host": os.getenv("DB_HOST", "localhost"),
    "port": int(os.getenv("DB_PORT", "5432")),
    "dbname": os.getenv("DB_NAME", "gridpulse"),
    "user": os.getenv("DB_USER", "gridpulse"),
    "password": os.getenv("DB_PASSWORD", "gridpulse"),
    "connect_timeout": 5,
}

INSERT_SQL = """
INSERT INTO alerts (reading_id, substation_id, alert_type, value, threshold, ts)
VALUES (%s, %s, %s, %s, %s, %s)
ON CONFLICT (reading_id, alert_type) DO NOTHING
"""

conn = None


def get_conn():
    global conn
    if conn is None or conn.closed:
        conn = psycopg2.connect(**DB)
    return conn


def save_alerts(reading, alerts):
    c = get_conn()
    try:
        with c.cursor() as cur:
            for a in alerts:
                cur.execute(INSERT_SQL, (
                    reading["reading_id"], reading["substation_id"], a["alert_type"],
                    a["value"], a["threshold"], reading["timestamp"],
                ))
        c.commit()
    except Exception:
        c.rollback()
        raise


def main():
    consumer = Consumer({
        "bootstrap.servers": BOOTSTRAP,
        "group.id": "alert-group",
        "enable.auto.commit": False,
        "auto.offset.reset": "earliest",
    })
    producer = Producer({"bootstrap.servers": BOOTSTRAP, "acks": "all"})
    consumer.subscribe(["grid.readings"])
    print("alert-service started", flush=True)

    while True:
        msg = consumer.poll(1.0)
        if msg is None:
            continue
        if msg.error():
            print(f"kafka error: {msg.error()}", flush=True)
            continue

        try:
            reading = json.loads(msg.value())
            alerts = evaluate(reading)
        except (ValueError, KeyError, TypeError):
            # malformed message: ingestion-service sends it to the DLQ, we just skip it
            consumer.commit(message=msg, asynchronous=False)
            continue

        if alerts:
            while True:  # retry until the DB write works; never skip an alert
                try:
                    save_alerts(reading, alerts)
                    break
                except psycopg2.Error as e:
                    print(f"db error, retrying in 2s: {e}", flush=True)
                    try:
                        if conn:
                            conn.close()
                    except psycopg2.Error as exc:
                        print(f"Database connection cleanup failed: {exc}")
                    time.sleep(2)

            for a in alerts:
                event = {**a, "reading_id": reading["reading_id"],
                         "substation_id": reading["substation_id"], "timestamp": reading["timestamp"]}
                producer.produce("grid.alerts", key=reading["substation_id"], value=json.dumps(event))
            producer.flush(10)
            print(f"ALERT {reading['substation_id']}: {[a['alert_type'] for a in alerts]}", flush=True)

        consumer.commit(message=msg, asynchronous=False)


if __name__ == "__main__":
    main()