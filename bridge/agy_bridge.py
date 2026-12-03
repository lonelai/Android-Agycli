#!/usr/bin/env python3
"""
Antigravity CLI (agy) Local Bridge Daemon for Android/Termux Ubuntu.
Zero external dependencies (Python 3 stdlib only).
Listens on 127.0.0.1:18765 and bridges the Android GUI App to local `agy`.
"""

import json
import os
import re
import shutil
import signal
import subprocess
import sys
import threading
import time
import uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse

HOST = os.environ.get("AGY_BRIDGE_HOST", "127.0.0.1")
PORT = int(os.environ.get("AGY_BRIDGE_PORT", "18765"))
SETTINGS_PATH = Path.home() / ".gemini" / "antigravity-cli" / "settings.json"
SESSIONS_PATH = Path.home() / ".gemini" / "antigravity-cli" / "bridge_sessions.json"

ACTIVE_PROCS = {}
PROCS_LOCK = threading.Lock()


def find_agy_bin() -> str:
    found = shutil.which("agy")
    if found:
        return found
    for candidate in [
        str(Path.home() / ".local" / "bin" / "agy"),
        str(Path.home() / ".antigravity" / "bin" / "agy"),
        "/usr/local/bin/agy",
        "/usr/bin/agy",
    ]:
        if os.path.isfile(candidate) and os.access(candidate, os.X_OK):
            return candidate
    return "agy"


def read_settings() -> dict:
    if not SETTINGS_PATH.exists():
        return {
            "agentMode": "default",
            "colorScheme": "system",
            "notifications": True,
            "verbosity": "normal",
            "sandbox": True,
            "permissionPreset": "Default",
            "permissions": {"allow": [], "ask": [], "deny": []},
        }
    try:
        with open(SETTINGS_PATH, "r", encoding="utf-8") as f:
            return json.load(f)
    except Exception:
        return {}


def write_settings(data: dict) -> dict:
    SETTINGS_PATH.parent.mkdir(parents=True, exist_ok=True)
    current = read_settings()
    current.update(data)
    with open(SETTINGS_PATH, "w", encoding="utf-8") as f:
        json.dump(current, f, indent=2, ensure_ascii=False)
    return current


def load_sessions() -> list:
    if not SESSIONS_PATH.exists():
        return []
    try:
        with open(SESSIONS_PATH, "r", encoding="utf-8") as f:
            return json.load(f)
    except Exception:
        return []


def save_session_entry(session_id: str, title: str, cwd: str):
    SESSIONS_PATH.parent.mkdir(parents=True, exist_ok=True)
    sessions = [s for s in load_sessions() if s.get("id") != session_id]
    sessions.insert(
        0,
        {
            "id": session_id,
            "title": title[:64],
            "cwd": cwd,
            "updatedAt": int(time.time() * 1000),
        },
    )
    with open(SESSIONS_PATH, "w", encoding="utf-8") as f:
        json.dump(sessions[:50], f, indent=2, ensure_ascii=False)


def run_quick_cmd(args: list, cwd: str = None, timeout: int = 15) -> dict:
    try:
        proc = subprocess.run(
            args,
            cwd=cwd or str(Path.home()),
            capture_output=True,
            text=True,
            timeout=timeout,
            env={**os.environ, "NO_COLOR": "1", "TERM": "dumb"},
        )
        return {
            "ok": proc.returncode == 0,
            "code": proc.returncode,
            "stdout": proc.stdout.strip(),
            "stderr": proc.stderr.strip(),
        }
    except FileNotFoundError:
        return {"ok": False, "code": 127, "stdout": "", "stderr": f"Command not found: {args[0]}"}
    except subprocess.TimeoutExpired:
        return {"ok": False, "code": 124, "stdout": "", "stderr": "Command timed out"}
    except Exception as e:
        return {"ok": False, "code": 1, "stdout": "", "stderr": str(e)}


def parse_list_lines(raw: str) -> list:
    items = []
    for line in raw.splitlines():
        clean = re.sub(r"\x1b\[[0-9;]*m", "", line).strip()
        if not clean or clean.startswith(("-", "=", "Available", "NAME", "MODEL", "AGENT")):
            continue
        token = clean.lstrip("*•- ").split()[0]
        if token and token not in items:
            items.append(token)
    return items


class BridgeHandler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, format, *args):
        sys.stderr.write(f"[agy-bridge] {self.address_string()} - {format % args}\n")

    def _send_cors_headers(self):
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
        self.send_header("Access-Control-Allow-Headers", "Content-Type")

    def _send_json(self, obj: dict, status: int = 200):
        body = json.dumps(obj, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self._send_cors_headers()
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def _read_json(self) -> dict:
        length = int(self.headers.get("Content-Length", "0"))
        if length <= 0:
            return {}
        raw = self.rfile.read(length)
        return json.loads(raw.decode("utf-8"))

    def do_OPTIONS(self):
        self.send_response(204)
        self._send_cors_headers()
        self.send_header("Content-Length", "0")
        self.end_headers()

    def do_GET(self):
        parsed = urlparse(self.path)
        path = parsed.path
        qs = parse_qs(parsed.query)
        agy = find_agy_bin()

        if path == "/":
            self._serve_web_fallback()
            return

        if path == "/api/health":
            ver = run_quick_cmd([agy, "--version"], timeout=5)
            self._send_json(
                {
                    "ok": True,
                    "bridgeVersion": "1.0.0",
                    "agyBin": agy,
                    "agyAvailable": ver["ok"],
                    "agyVersion": ver["stdout"] or ver["stderr"],
                    "homeDir": str(Path.home()),
                    "cwd": os.getcwd(),
                }
            )
            return

        if path == "/api/models":
            res = run_quick_cmd([agy, "models"], timeout=10)
            models = parse_list_lines(res["stdout"]) if res["ok"] else []
            self._send_json({"ok": res["ok"], "models": models, "raw": res["stdout"], "error": res["stderr"]})
            return

        if path == "/api/agents":
            res = run_quick_cmd([agy, "agents"], timeout=10)
            agents = parse_list_lines(res["stdout"]) if res["ok"] else []
            self._send_json({"ok": res["ok"], "agents": agents, "raw": res["stdout"], "error": res["stderr"]})
            return

        if path == "/api/settings":
            self._send_json({"ok": True, "path": str(SETTINGS_PATH), "settings": read_settings()})
            return

        if path == "/api/sessions":
            self._send_json({"ok": True, "sessions": load_sessions()})
            return

        if path == "/api/files":
            target = qs.get("dir", [str(Path.home())])[0]
            p = Path(target).expanduser()
            if not p.exists() or not p.is_dir():
                self._send_json({"ok": False, "error": f"Directory not found: {target}", "entries": []}, 404)
                return
            entries = []
            try:
                for child in sorted(p.iterdir(), key=lambda x: (not x.is_dir(), x.name.lower())):
                    if child.name.startswith(".") and child.name not in {".gemini", ".github"}:
                        continue
                    entries.append(
                        {
                            "name": child.name,
                            "path": str(child),
                            "isDir": child.is_dir(),
                            "size": child.stat().st_size if child.is_file() else 0,
                        }
                    )
            except PermissionError:
                pass
            self._send_json(
                {
                    "ok": True,
                    "dir": str(p),
                    "parent": str(p.parent) if p.parent != p else "",
                    "entries": entries[:300],
                }
            )
            return

        if path == "/api/diff":
            cwd = qs.get("cwd", [str(Path.home())])[0]
            status_res = run_quick_cmd(["git", "status", "--short"], cwd=cwd, timeout=10)
            diff_res = run_quick_cmd(["git", "diff"], cwd=cwd, timeout=10)
            staged_res = run_quick_cmd(["git", "diff", "--cached"], cwd=cwd, timeout=10)
            self._send_json(
                {
                    "ok": True,
                    "status": status_res["stdout"],
                    "diff": diff_res["stdout"],
                    "staged": staged_res["stdout"],
                    "error": diff_res["stderr"] if not diff_res["ok"] else "",
                }
            )
            return

        self._send_json({"ok": False, "error": "Not found"}, 404)

    def do_POST(self):
        parsed = urlparse(self.path)
        path = parsed.path

        if path == "/api/settings":
            body = self._read_json()
            updated = write_settings(body.get("settings", body))
            self._send_json({"ok": True, "settings": updated})
            return

        if path == "/api/chat/cancel":
            body = self._read_json()
            run_id = body.get("runId", "")
            killed = False
            with PROCS_LOCK:
                proc = ACTIVE_PROCS.pop(run_id, None)
                if proc and proc.poll() is None:
                    proc.terminate()
                    killed = True
            self._send_json({"ok": True, "killed": killed})
            return

        if path == "/api/slash":
            body = self._read_json()
            cmd_text = body.get("command", "").strip()
            cwd = body.get("cwd") or str(Path.home())
            conversation_id = body.get("conversationId") or ""
            agy = find_agy_bin()
            args = [agy, "-p", cmd_text, "--output-format", "json"]
            if conversation_id:
                args.extend(["--conversation", conversation_id])
            res = run_quick_cmd(args, cwd=cwd, timeout=60)
            self._send_json(res)
            return

        if path == "/api/chat/stream":
            self._handle_chat_stream()
            return

        self._send_json({"ok": False, "error": "Not found"}, 404)

    def _handle_chat_stream(self):
        body = self._read_json()
        prompt = body.get("prompt", "").strip()
        cwd = body.get("cwd") or str(Path.home())
        mode = body.get("mode", "")
        model = body.get("model", "")
        effort = body.get("effort", "")
        agent = body.get("agent", "")
        conversation_id = body.get("conversationId", "")
        continue_last = bool(body.get("continueLast", False))
        add_dirs = body.get("addDirs", [])
        sandbox = bool(body.get("sandbox", False))
        skip_perms = bool(body.get("dangerouslySkipPermissions", False))
        run_id = body.get("runId") or str(uuid.uuid4())

        if not prompt:
            self._send_json({"ok": False, "error": "Prompt is empty"}, 400)
            return

        self.send_response(200)
        self._send_cors_headers()
        self.send_header("Content-Type", "text/event-stream; charset=utf-8")
        self.send_header("Cache-Control", "no-cache")
        self.send_header("Connection", "close")
        self.end_headers()

        def emit(event_type: str, payload: dict):
            data = json.dumps({"type": event_type, **payload}, ensure_ascii=False)
            self.wfile.write(f"data: {data}\n\n".encode("utf-8"))
            self.wfile.flush()

        # Direct shell execution when prompt begins with '!'
        if prompt.startswith("!"):
            shell_cmd = prompt[1:].strip()
            emit("meta", {"runId": run_id, "shell": True, "command": shell_cmd})
            proc = subprocess.Popen(
                ["bash", "-lc", shell_cmd],
                cwd=cwd,
                stdout=subprocess.PIPE,
                stderr=subprocess.STDOUT,
                text=True,
                bufsize=1,
            )
            with PROCS_LOCK:
                ACTIVE_PROCS[run_id] = proc
            try:
                for line in iter(proc.stdout.readline, ""):
                    emit("delta", {"text": line})
                code = proc.wait()
                emit("done", {"code": code, "runId": run_id})
            finally:
                with PROCS_LOCK:
                    ACTIVE_PROCS.pop(run_id, None)
            return

        agy = find_agy_bin()
        cmd = [agy, "-p", prompt, "--output-format", "stream-json"]
        if mode and mode != "default":
            cmd.extend(["--mode", mode])
        if model:
            cmd.extend(["--model", model])
        if effort:
            cmd.extend(["--effort", effort])
        if agent:
            cmd.extend(["--agent", agent])
        if conversation_id:
            cmd.extend(["--conversation", conversation_id])
        elif continue_last:
            cmd.append("-c")
        for d in add_dirs:
            if d:
                cmd.extend(["--add-dir", d])
        if sandbox:
            cmd.append("--sandbox")
        if skip_perms:
            cmd.append("--dangerously-skip-permissions")

        emit("meta", {"runId": run_id, "command": " ".join(cmd)})

        try:
            proc = subprocess.Popen(
                cmd,
                cwd=cwd,
                stdout=subprocess.PIPE,
                stderr=subprocess.PIPE,
                text=True,
                bufsize=1,
                env={**os.environ, "NO_COLOR": "1"},
            )
        except FileNotFoundError:
            emit("error", {"message": f"未找到 agy 命令 ({agy})，请确认已在 Ubuntu 中安装 Antigravity CLI。"})
            emit("done", {"code": 127, "runId": run_id})
            return

        with PROCS_LOCK:
            ACTIVE_PROCS[run_id] = proc

        detected_session_id = conversation_id or run_id

        def read_stderr():
            for err_line in iter(proc.stderr.readline, ""):
                if err_line.strip():
                    emit("stderr", {"text": err_line})

        err_thread = threading.Thread(target=read_stderr, daemon=True)
        err_thread.start()

        try:
            for raw_line in iter(proc.stdout.readline, ""):
                line = raw_line.strip()
                if not line:
                    continue
                try:
                    evt = json.loads(line)
                    sid = evt.get("conversation_id") or evt.get("session_id") or evt.get("conversationId")
                    if sid:
                        detected_session_id = sid
                    emit("agy_event", {"event": evt, "conversationId": detected_session_id})
                except json.JSONDecodeError:
                    emit("delta", {"text": raw_line})
            code = proc.wait()
            err_thread.join(timeout=1.0)
            save_session_entry(detected_session_id, prompt, cwd)
            emit("done", {"code": code, "runId": run_id, "conversationId": detected_session_id})
        except BrokenPipeError:
            proc.terminate()
        finally:
            with PROCS_LOCK:
                ACTIVE_PROCS.pop(run_id, None)

    def _serve_web_fallback(self):
        html = """<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1"/>
<title>Antigravity Local Web</title>
<style>
:root{--bg:#f4f5f8;--surface:#ffffff;--text:#111318;--muted:#606675;--border:rgba(17,19,24,.10);--glass:rgba(255,255,255,.58);--accent:#1a6dff}
[data-theme="dark"]{--bg:#0d0f14;--surface:#161922;--text:#f1f3f8;--muted:#9aa1b2;--border:rgba(255,255,255,.12);--glass:rgba(22,25,34,.52);--accent:#5b9bff}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--text);font-family:-apple-system,BlinkMacSystemFont,sans-serif}
.topbar{position:fixed;top:12px;left:12px;right:12px;display:flex;justify-content:space-between;pointer-events:none;z-index:10}
.circle-btn{pointer-events:auto;width:44px;height:44px;border-radius:9999px;background:var(--glass);backdrop-filter:blur(18px);-webkit-backdrop-filter:blur(18px);border:1px solid var(--border);color:var(--text);display:grid;place-items:center;cursor:pointer;font-size:18px}
.chat{padding:72px 14px 110px;max-width:760px;margin:0 auto;display:flex;flex-direction:column;gap:12px}
.card{background:var(--surface);border:1px solid var(--border);border-radius:18px;padding:14px 16px;white-space:pre-wrap;line-height:1.55}
.user{align-self:flex-end;background:var(--accent);color:#fff;border:none}
.dock{position:fixed;bottom:12px;left:12px;right:12px;max-width:760px;margin:0 auto;display:flex;gap:8px;background:var(--surface);border:1px solid var(--border);border-radius:20px;padding:8px}
input{flex:1;background:transparent;border:none;color:var(--text);font-size:15px;outline:none;padding:6px 8px}
.send{border:none;background:var(--accent);color:#fff;border-radius:14px;padding:8px 16px;font-weight:600}
</style>
</head>
<body>
<div class="topbar">
  <button class="circle-btn" onclick="checkHealth()" title="状态">⚡</button>
  <button class="circle-btn" onclick="toggleTheme()" title="明暗切换">◐</button>
</div>
<div class="chat" id="chat"><div class="card">Antigravity Local Bridge 已就绪。你可以在手机浏览器直接使用，或使用原生 Android APK 连接 127.0.0.1:18765。</div></div>
<div class="dock"><input id="prompt" placeholder="输入指令、/命令 或 !终端命令..."/><button class="send" onclick="send()">发送</button></div>
<script>
function toggleTheme(){document.documentElement.dataset.theme=document.documentElement.dataset.theme==='dark'?'light':'dark'}
async function checkHealth(){const r=await fetch('/api/health').then(x=>x.json());addMsg('Bridge OK · agy: '+(r.agyVersion||r.agyBin),false)}
function addMsg(t,u){const d=document.createElement('div');d.className='card'+(u?' user':'');d.textContent=t;document.getElementById('chat').appendChild(d);window.scrollTo(0,document.body.scrollHeight);return d}
async function send(){const i=document.getElementById('prompt');const p=i.value.trim();if(!p)return;i.value='';addMsg(p,true);const out=addMsg('思考中...',false);const resp=await fetch('/api/chat/stream',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({prompt:p})});const reader=resp.body.getReader();const dec=new TextDecoder();let buf='',acc='';while(true){const{value,done}=await reader.read();if(done)break;buf+=dec.decode(value,{stream:true});for(const part of buf.split('\n\n')){if(!part.startsWith('data: '))continue;const obj=JSON.parse(part.slice(6));if(obj.type==='delta')acc+=obj.text;else if(obj.type==='agy_event')acc+=(obj.event.text||obj.event.content||obj.event.delta||JSON.stringify(obj.event))+'\n';else if(obj.type==='error')acc+='\n[Error] '+obj.message;out.textContent=acc||'...';}buf=buf.slice(buf.lastIndexOf('\n\n')+2);}}
</script>
</body>
</html>""".encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(html)))
        self.end_headers()
        self.wfile.write(html)


def main():
    server = ThreadingHTTPServer((HOST, PORT), BridgeHandler)
    print(f"Antigravity Bridge listening on http://{HOST}:{PORT} (agy={find_agy_bin()})", flush=True)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
