import os
from datetime import datetime
from typing import Optional

import psycopg2
from fastapi import FastAPI, Query
from psycopg2.extras import RealDictCursor

app = FastAPI(title="GridPulse API", version="0.1.0")

DB = dict(
    host=os.getenv("DB_HOST", "localhost"),
    port=int(os.getenv("DB_PORT", "5432")),
    dbname=os.getenv("DB_NAME", "gridpulse"),
    user=os.getenv("DB_USER", "gridpulse"),
    password=os.getenv("DB_PASSWORD", "gridpulse"),
    connect_timeout=5,
)


def run(sql: str, params: tuple = ()):
    conn = psycopg2.connect(**DB)
    try:
        with conn.cursor(cursor_factory=RealDictCursor) as cur:
            cur.execute(sql, params)
            return cur.fetchall()
    finally:
        conn.close()


@app.get("/health")
def health():
    return {"status": "ok"}


@app.get("/substations")
def substations():
    rows = run("SELECT DISTINCT substation_id FROM readings ORDER BY substation_id")
    return [r["substation_id"] for r in rows]


@app.get("/readings/latest")
def latest(substation_id: Optional[str] = None):
    sql = "SELECT DISTINCT ON (substation_id) * FROM readings"
    params: tuple = ()
    if substation_id:
        sql += " WHERE substation_id = %s"
        params = (substation_id,)
    sql += " ORDER BY substation_id, ts DESC"
    return run(sql, params)


@app.get("/readings")
def readings(
    substation_id: Optional[str] = None,
    from_: Optional[datetime] = Query(None, alias="from"),
    to: Optional[datetime] = None,
    limit: int = Query(100, ge=1, le=1000),
):
    conds, params = [], []
    if substation_id:
        conds.append("substation_id = %s"); params.append(substation_id)
    if from_:
        conds.append("ts >= %s"); params.append(from_)
    if to:
        conds.append("ts <= %s"); params.append(to)
    where = ("WHERE " + " AND ".join(conds)) if conds else ""
    params.append(limit)
    return run(f"SELECT * FROM readings {where} ORDER BY ts DESC LIMIT %s", tuple(params))


@app.get("/alerts")
def alerts(status: Optional[str] = "active", limit: int = Query(100, ge=1, le=1000)):
    if status and status.lower() != "all":
        return run("SELECT * FROM alerts WHERE status = %s ORDER BY ts DESC LIMIT %s",
                   (status.upper(), limit))
    return run("SELECT * FROM alerts ORDER BY ts DESC LIMIT %s", (limit,))


@app.get("/stats")
def stats():
    per_sub = run("SELECT substation_id, COUNT(*) AS readings FROM readings "
                  "GROUP BY substation_id ORDER BY substation_id")
    alert_totals = run("SELECT alert_type, COUNT(*) AS total FROM alerts "
                       "GROUP BY alert_type ORDER BY alert_type")
    return {"readings_per_substation": per_sub, "alerts_by_type": alert_totals}