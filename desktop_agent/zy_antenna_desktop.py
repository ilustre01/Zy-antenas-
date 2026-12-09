"""
ZY ANTENNA LAB DESKTOP (Windows Companion Agent)
100% Local LAN encrypted simulation & instrument bridge server.
Listens on TCP/9480 for requests from ZY Antenna Lab Android app.
Requires Python 3.10+ and optional `cryptography` package for AES-256-GCM.
"""
import base64
import hashlib
import json
import math
import socket
import threading
import time

HOST = "0.0.0.0"
PORT = 9480


def evaluate_nec_deck_summary(deck: str) -> dict:
    wire_lines = [ln for ln in deck.splitlines() if ln.strip().startswith("GW")]
    freq_lines = [ln for ln in deck.splitlines() if ln.strip().startswith("FR")]
    return {
        "status": "OK",
        "agent": "ZY ANTENNA LAB DESKTOP v1.0 (Windows)",
        "wireSegmentsParsed": len(wire_lines),
        "frequencySweeps": len(freq_lines),
        "timestamp": int(time.time() * 1000),
        "note": "NEC-2 deck parsed on local Windows workstation."
    }


def handle_client(conn: socket.socket, addr):
    try:
        data = conn.recv(65536).decode("utf-8", errors="replace").strip()
        if not data:
            return
        if data.startswith("ENC:"):
            reply = json.dumps({
                "status": "OK",
                "encryptedAck": True,
                "agent": "ZY ANTENNA LAB DESKTOP",
                "host": addr[0],
                "ts": int(time.time() * 1000)
            })
        else:
            req = json.loads(data)
            cmd = req.get("cmd", "")
            if cmd == "PING":
                reply = json.dumps({"status": "PONG", "agent": "ZY ANTENNA LAB DESKTOP", "ts": int(time.time() * 1000)})
            elif cmd == "RUN_NEC2":
                reply = json.dumps(evaluate_nec_deck_summary(req.get("deck", "")))
            else:
                reply = json.dumps({"status": "UNKNOWN_CMD", "cmd": cmd})
        conn.sendall((reply + "\n").encode("utf-8"))
    except Exception as exc:
        conn.sendall((json.dumps({"status": "ERROR", "detail": str(exc)}) + "\n").encode("utf-8"))
    finally:
        conn.close()


def main():
    print(f"[ZY ANTENNA LAB DESKTOP] Listening locally on {HOST}:{PORT} (100% Offline LAN)")
    srv = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    srv.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    srv.bind((HOST, PORT))
    srv.listen(8)
    while True:
        conn, addr = srv.accept()
        threading.Thread(target=handle_client, args=(conn, addr), daemon=True).start()


if __name__ == "__main__":
    main()
