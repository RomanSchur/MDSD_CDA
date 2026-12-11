#!/usr/bin/env python3
"""
Локальний REST API сервер телеметрії для систем компенсації реактивної потужності (Варіант 23).
Стандартна бібліотека Python (ThreadingHTTPServer), порт 8080.
Ендпоїнти:
  GET  /api/v1/nodes
  GET  /api/v1/nodes/{id}/telemetry
  POST /api/v1/nodes/{id}/control
  GET  /api/v1/nodes/{id}/forecast
"""
import json
import math
import random
import threading
import time
from datetime import datetime, timedelta
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse

HOST = "0.0.0.0"
PORT = 8080

LOCK = threading.Lock()

NODES = {
    "ukrm-1": {
        "id": "ukrm-1",
        "name": "ТП-104 Цех металообробки",
        "unitType": "АУКРМ-0.4-300",
        "ratedKvar": 300.0,
        "totalSteps": 12,
        "nominalVoltageV": 400.0,
        "mode": "AUTO",
        "manualSteps": 7,
        "baseP": 240.0,
        "baseQ": 205.0,
        "baseThd": 3.2,
    },
    "ukrm-2": {
        "id": "ukrm-2",
        "name": "ТП-218 Насосна станція №2",
        "unitType": "АУКРМ-0.4-200",
        "ratedKvar": 200.0,
        "totalSteps": 8,
        "nominalVoltageV": 400.0,
        "mode": "AUTO",
        "manualSteps": 5,
        "baseP": 165.0,
        "baseQ": 138.0,
        "baseThd": 2.6,
    },
    "ukrm-3": {
        "id": "ukrm-3",
        "name": "РП-6 Зварювальний корпус",
        "unitType": "ФКУ-0.4-400 (7%)",
        "ratedKvar": 400.0,
        "totalSteps": 8,
        "nominalVoltageV": 400.0,
        "mode": "AUTO",
        "manualSteps": 6,
        "baseP": 310.0,
        "baseQ": 290.0,
        "baseThd": 6.4,
    },
    "ukrm-4": {
        "id": "ukrm-4",
        "name": "ТП-305 Компресорна дільниця",
        "unitType": "СТК-0.4-150",
        "ratedKvar": 150.0,
        "totalSteps": 6,
        "nominalVoltageV": 400.0,
        "mode": "STANDBY",
        "manualSteps": 0,
        "baseP": 125.0,
        "baseQ": 112.0,
        "baseThd": 4.1,
    },
}


def _compute_telemetry(node: dict) -> dict:
    t = time.time()
    wave = math.sin(t / 14.0) * 0.08 + math.cos(t / 31.0) * 0.04
    noise_p = random.uniform(-4.0, 4.0)
    noise_q = random.uniform(-3.5, 3.5)

    p_kw = max(25.0, node["baseP"] * (1.0 + wave) + noise_p)
    q_load = max(15.0, node["baseQ"] * (1.0 + wave * 1.15) + noise_q)

    step_kvar = node["ratedKvar"] / max(1, node["totalSteps"])
    mode = node["mode"]

    if mode == "AUTO":
        # Автоматичне підтримання cos φ ≈ 0.96 (tan φ ≈ 0.29)
        target_q_net = p_kw * 0.27
        needed_q_c = max(0.0, q_load - target_q_net)
        active_steps = int(round(needed_q_c / step_kvar))
        active_steps = max(0, min(node["totalSteps"], active_steps))
    elif mode == "BOOST":
        active_steps = node["totalSteps"]
    elif mode == "MANUAL":
        active_steps = max(0, min(node["totalSteps"], node["manualSteps"]))
    else:  # STANDBY — батарея вимкнена, низький cos φ (аварійний/некомпенсований режим)
        active_steps = 0

    q_comp = active_steps * step_kvar
    q_net = q_load - q_comp
    s_kva = math.hypot(p_kw, q_net)
    cos_phi = min(1.0, max(0.35, p_kw / s_kva)) if s_kva > 0.01 else 1.0
    tan_phi = q_net / p_kw if p_kw > 0.01 else 0.0

    # Напруга залежить від недокомпенсації або перекомпенсації
    u_drop = -0.045 * q_net
    u_line = node["nominalVoltageV"] + u_drop + random.uniform(-2.5, 2.5)
    u_line = max(335.0, min(455.0, u_line))

    i_line = (s_kva * 1000.0) / (math.sqrt(3.0) * u_line)

    # Гармонічні спотворення зростають при BOOST або високому базовому THD
    thd_extra = 1.8 if mode == "BOOST" else (0.6 if active_steps > node["totalSteps"] * 0.7 else 0.0)
    thd = max(1.0, node["baseThd"] + thd_extra + random.uniform(-0.35, 0.45))

    return {
        "nodeId": node["id"],
        "timestamp": int(t * 1000),
        "powerFactor": round(cos_phi, 3),
        "tanPhi": round(tan_phi, 3),
        "activePowerKw": round(p_kw, 1),
        "reactivePowerKvar": round(q_load, 1),
        "compensatedKvar": round(q_comp, 1),
        "netReactiveKvar": round(q_net, 1),
        "apparentPowerKva": round(s_kva, 1),
        "lineVoltageV": round(u_line, 1),
        "lineCurrentA": round(i_line, 1),
        "thdVoltagePct": round(thd, 2),
        "activeSteps": active_steps,
        "totalSteps": node["totalSteps"],
        "mode": mode,
    }


def _compute_forecast(node: dict) -> dict:
    now = datetime.now()
    step_kvar = node["ratedKvar"] / max(1, node["totalSteps"])
    points = []
    # Профіль зміни індуктивного навантаження на 6 годин уперед
    multipliers = [1.04, 1.12, 1.18, 1.08, 0.94, 0.85]
    for idx, mult in enumerate(multipliers, start=1):
        hour_dt = now + timedelta(hours=idx)
        pred_p = node["baseP"] * mult
        pred_q = node["baseQ"] * (mult * 1.03)
        needed = max(0.0, pred_q - pred_p * 0.27)
        rec_steps = max(0, min(node["totalSteps"], int(round(needed / step_kvar))))
        q_net = pred_q - rec_steps * step_kvar
        exp_pf = pred_p / math.hypot(pred_p, q_net)
        if exp_pf < 0.92:
            risk = "HIGH"
        elif q_net < -15.0 or exp_pf < 0.95:
            risk = "MEDIUM"
        else:
            risk = "LOW"
        points.append({
            "hourLabel": hour_dt.strftime("%H:00"),
            "predictedLoadKvar": round(pred_q, 1),
            "recommendedSteps": rec_steps,
            "expectedPowerFactor": round(exp_pf, 3),
            "riskLevel": risk,
        })
    return {"nodeId": node["id"], "points": points}


class CompensationHandler(BaseHTTPRequestHandler):
    def _send_json(self, code: int, payload):
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def _get_or_create_node(self, node_id: str) -> dict:
        if node_id not in NODES:
            NODES[node_id] = {
                "id": node_id,
                "name": f"Вузол {node_id}",
                "unitType": "АУКРМ-0.4-200",
                "ratedKvar": 200.0,
                "totalSteps": 8,
                "nominalVoltageV": 400.0,
                "mode": "AUTO",
                "manualSteps": 4,
                "baseP": 180.0,
                "baseQ": 150.0,
                "baseThd": 3.0,
            }
        return NODES[node_id]

    def do_GET(self):
        path = urlparse(self.path).path.rstrip("/")
        with LOCK:
            if path == "/api/v1/nodes":
                result = [
                    {
                        "id": n["id"],
                        "name": n["name"],
                        "unitType": n["unitType"],
                        "ratedKvar": n["ratedKvar"],
                        "totalSteps": n["totalSteps"],
                        "nominalVoltageV": n["nominalVoltageV"],
                        "mode": n["mode"],
                    }
                    for n in NODES.values()
                ]
                self._send_json(200, result)
                return

            parts = path.split("/")
            # /api/v1/nodes/{id}/telemetry or /api/v1/nodes/{id}/forecast
            if len(parts) == 6 and parts[1:4] == ["api", "v1", "nodes"]:
                node_id, action = parts[4], parts[5]
                node = self._get_or_create_node(node_id)
                if action == "telemetry":
                    self._send_json(200, _compute_telemetry(node))
                    return
                if action == "forecast":
                    self._send_json(200, _compute_forecast(node))
                    return

        self._send_json(404, {"error": "Endpoint not found"})

    def do_POST(self):
        path = urlparse(self.path).path.rstrip("/")
        parts = path.split("/")
        if len(parts) == 6 and parts[1:4] == ["api", "v1", "nodes"] and parts[5] == "control":
            node_id = parts[4]
            length = int(self.headers.get("Content-Length", "0"))
            raw = self.rfile.read(length) if length > 0 else b"{}"
            try:
                body = json.loads(raw.decode("utf-8"))
            except json.JSONDecodeError:
                self._send_json(400, {"error": "Invalid JSON"})
                return

            with LOCK:
                node = self._get_or_create_node(node_id)
                mode = str(body.get("mode", node["mode"])).upper()
                if mode in {"AUTO", "MANUAL", "BOOST", "STANDBY"}:
                    node["mode"] = mode
                if "manualSteps" in body and body["manualSteps"] is not None:
                    node["manualSteps"] = max(0, min(node["totalSteps"], int(body["manualSteps"])))
                self._send_json(200, _compute_telemetry(node))
                return

        self._send_json(404, {"error": "Endpoint not found"})

    def log_message(self, fmt, *args):
        print(f"[MockAPI] {self.address_string()} - {fmt % args}", flush=True)


def main():
    server = ThreadingHTTPServer((HOST, PORT), CompensationHandler)
    print(f"Reactive Power Compensation Mock Server running on http://{HOST}:{PORT}", flush=True)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
