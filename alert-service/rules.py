import os

LIMITS = {
    "v_min": float(os.getenv("V_MIN", "10.45")),
    "v_max": float(os.getenv("V_MAX", "11.55")),
    "f_min": float(os.getenv("F_MIN", "49.5")),
    "f_max": float(os.getenv("F_MAX", "50.5")),
    "i_max": float(os.getenv("I_MAX", "400")),
}


def evaluate(reading: dict, limits: dict = LIMITS) -> list[dict]:
    alerts = []
    v = reading["voltage_kv"]
    f = reading["frequency_hz"]
    i = reading["current_a"]

    if v < limits["v_min"]:
        alerts.append({"alert_type": "VOLTAGE_LOW", "value": v, "threshold": limits["v_min"]})
    if v > limits["v_max"]:
        alerts.append({"alert_type": "VOLTAGE_HIGH", "value": v, "threshold": limits["v_max"]})
    if f < limits["f_min"]:
        alerts.append({"alert_type": "FREQUENCY_DEVIATION", "value": f, "threshold": limits["f_min"]})
    elif f > limits["f_max"]:
        alerts.append({"alert_type": "FREQUENCY_DEVIATION", "value": f, "threshold": limits["f_max"]})
    if i > limits["i_max"]:
        alerts.append({"alert_type": "OVERLOAD", "value": i, "threshold": limits["i_max"]})
    return alerts