CREATE TABLE IF NOT EXISTS readings (
  id            BIGSERIAL PRIMARY KEY,
  reading_id    UUID UNIQUE NOT NULL,
  substation_id VARCHAR(20) NOT NULL,
  ts            TIMESTAMPTZ NOT NULL,
  voltage_kv    NUMERIC(6,3) NOT NULL,
  current_a     NUMERIC(8,2) NOT NULL,
  frequency_hz  NUMERIC(5,3) NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_readings_sub_ts ON readings (substation_id, ts DESC);

CREATE TABLE IF NOT EXISTS alerts (
  id            BIGSERIAL PRIMARY KEY,
  reading_id    UUID NOT NULL,
  substation_id VARCHAR(20) NOT NULL,
  alert_type    VARCHAR(30) NOT NULL,
  value         NUMERIC(10,3) NOT NULL,
  threshold     NUMERIC(10,3) NOT NULL,
  ts            TIMESTAMPTZ NOT NULL,
  status        VARCHAR(10) NOT NULL DEFAULT 'ACTIVE',
  UNIQUE (reading_id, alert_type)
);
CREATE INDEX IF NOT EXISTS idx_alerts_status_ts ON alerts (status, ts DESC);