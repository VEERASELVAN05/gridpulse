from rules import evaluate


def base():
    return {"voltage_kv": 11.0, "frequency_hz": 50.0, "current_a": 250.0}


def types(r):
    return [a["alert_type"] for a in evaluate(r)]


def test_normal_reading_no_alerts():
    assert evaluate(base()) == []


def test_voltage_low():
    r = base(); r["voltage_kv"] = 10.0
    assert types(r) == ["VOLTAGE_LOW"]


def test_voltage_high():
    r = base(); r["voltage_kv"] = 12.0
    assert types(r) == ["VOLTAGE_HIGH"]


def test_frequency_low_and_high():
    r = base(); r["frequency_hz"] = 49.0
    assert types(r) == ["FREQUENCY_DEVIATION"]
    r["frequency_hz"] = 51.0
    assert types(r) == ["FREQUENCY_DEVIATION"]


def test_overload():
    r = base(); r["current_a"] = 450
    assert types(r) == ["OVERLOAD"]


def test_boundaries_are_not_alerts():
    r = base(); r["voltage_kv"] = 10.45; r["frequency_hz"] = 49.5; r["current_a"] = 400
    assert evaluate(r) == []