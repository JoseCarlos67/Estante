#!/usr/bin/env python3
"""
Estante — Mapa de Personagens (Linux & Windows Desktop Studio)
Cross-platform desktop application for creating and editing
100% Android-compatible Estante character relationship maps,
with bidirectional Google Drive auto-sync.

Backends (selected automatically):
1. Linux: Native GTK 4 + WebKit 6.0
2. Windows (or Linux without GTK4): Native pywebview (Edge WebView2)
3. Zero-dependency fallback (Windows/Linux/macOS): Local HTTP server + Edge/Chrome app window
"""

import base64
import http.server
import json
import platform
import re
import shutil
import socketserver
import subprocess
import sys
import tempfile
import threading
import webbrowser
from pathlib import Path

from drive_sync import EstanteDriveSync

APP_ID = "com.carlos.estante.mapa"
APP_TITLE = "Estante — Mapa de Personagens"
# Support both running from source and frozen PyInstaller (--onefile) .exe on Windows
BASE_DIR = Path(getattr(sys, "_MEIPASS", Path(__file__).resolve().parent))
UI_DIR = BASE_DIR / "ui"
UI_INDEX = UI_DIR / "index.html"
ICON_PNG = BASE_DIR / "icons" / "estante-mapa.png"
ICON_ICO = BASE_DIR / "icons" / "estante-mapa.ico"


def slugify(text: str) -> str:
    slug = re.sub(r"[^a-z0-9]+", "-", (text or "mapa").lower()).strip("-")
    return slug or "mapa"


def push_json_via_adb(content: str, book_title: str) -> tuple[bool, str]:
    filename = f"mapa-{slugify(book_title)}.json"
    tmp_path = Path(tempfile.gettempdir()) / filename
    try:
        tmp_path.write_text(content, encoding="utf-8")
        check = subprocess.run(
            ["adb", "devices"],
            capture_output=True,
            text=True,
            timeout=5,
        )
        devices = [
            line.split()[0]
            for line in check.stdout.splitlines()[1:]
            if line.strip() and "\tdevice" in line
        ]
        if not devices:
            return (
                False,
                "Nenhum celular conectado via USB/ADB. Use 'Exportar JSON' para salvar no PC.",
            )

        target = devices[0]
        dest = f"/sdcard/Download/{filename}"
        res = subprocess.run(
            ["adb", "-s", target, "push", str(tmp_path), dest],
            capture_output=True,
            text=True,
            timeout=15,
        )
        if res.returncode == 0:
            return True, f"Enviado para Downloads do celular: {filename}"
        err = (res.stderr or res.stdout).strip()
        return False, f"Erro ADB: {err}"
    except FileNotFoundError:
        return (
            False,
            "ADB não encontrado no sistema. Use 'Exportar JSON' para salvar no PC.",
        )
    except Exception as exc:
        return False, f"Erro ao enviar para o celular: {exc}"


# ---------------------------------------------------------------------------
# Backend 1: Native Linux GTK 4 + WebKit 6.0
# ---------------------------------------------------------------------------
def run_gtk4(initial_file: Path | None, drive: EstanteDriveSync) -> bool:
    try:
        import gi

        gi.require_version("Gtk", "4.0")
        gi.require_version("WebKit", "6.0")
        from gi.repository import Gio, GLib, Gtk, WebKit
    except Exception:
        return False

    class EstanteMapaWindow(Gtk.ApplicationWindow):
        def __init__(self, app: Gtk.Application):
            super().__init__(application=app, title=APP_TITLE)
            self.set_default_size(1320, 840)
            self.set_icon_name("estante-mapa")
            self.initial_file = initial_file
            self.current_file_path: Path | None = initial_file

            content_manager = WebKit.UserContentManager()
            content_manager.register_script_message_handler("estante")
            content_manager.connect("script-message-received::estante", self._on_js_message)

            self.webview = WebKit.WebView(user_content_manager=content_manager)
            settings = self.webview.get_settings()
            settings.set_allow_file_access_from_file_urls(True)
            settings.set_allow_universal_access_from_file_urls(True)
            settings.set_enable_developer_extras(True)

            self.webview.connect("load-changed", self._on_load_changed)
            self.set_child(self.webview)
            self.webview.load_uri(UI_INDEX.as_uri())

        def _on_load_changed(self, _webview, load_event):
            if load_event == WebKit.LoadEvent.FINISHED:
                self._call_js("window.onNativeDriveResponse", "status", drive.get_status())
                if self.initial_file:
                    path = self.initial_file
                    self.initial_file = None
                    if path.is_file():
                        try:
                            raw = path.read_text(encoding="utf-8")
                            self._call_js("window.onNativeJsonLoaded", raw, path.name)
                        except Exception as exc:
                            self._call_js("window.onNativeToast", f"Erro ao abrir arquivo: {exc}", True)

        def _call_js(self, fn_name: str, *args):
            if getattr(self, "_destroyed", False):
                return
            try:
                serialized = ", ".join(json.dumps(arg, ensure_ascii=False) for arg in args)
                self.webview.evaluate_javascript(f"{fn_name}({serialized});", -1, None, None, None, None, None)
            except Exception:
                pass

        def _call_js_threadsafe(self, fn_name: str, *args):
            GLib.idle_add(lambda: (self._call_js(fn_name, *args), False)[1])

        def _run_bg(self, fn):
            threading.Thread(target=fn, daemon=True).start()

        def _on_js_message(self, _manager, js_result):
            try:
                payload = json.loads(js_result.to_string())
            except Exception as exc:
                print(f"[EstanteMapa] Invalid JS message: {exc}", file=sys.stderr)
                return

            action = payload.get("action")
            if action == "open_json":
                self._open_json_dialog()
            elif action == "save_json":
                self._save_json_dialog(payload.get("content", "{}"), payload.get("bookTitle", "mapa"))
            elif action == "save_png":
                self._save_png_dialog(payload.get("dataUrl", ""), payload.get("bookTitle", "mapa"))
            elif action == "push_adb":
                self._run_bg(
                    lambda: (
                        lambda res: self._call_js_threadsafe("window.onNativeToast", res[1], not res[0])
                    )(push_json_via_adb(payload.get("content", "{}"), payload.get("bookTitle", "mapa")))
                )
            elif action == "drive_status":
                self._call_js("window.onNativeDriveResponse", "status", drive.get_status())
            elif action == "drive_pick_secret":
                self._pick_client_secret_dialog()
            elif action == "drive_sign_in":
                def work():
                    ok, msg, st = drive.sign_in()
                    self._call_js_threadsafe(
                        "window.onNativeDriveResponse",
                        "sign_in",
                        {"ok": ok, "message": msg, "status": st},
                    )
                self._run_bg(work)
            elif action == "drive_sign_out":
                st = drive.sign_out()
                self._call_js("window.onNativeDriveResponse", "sign_out", {"ok": True, "status": st})
            elif action == "drive_fetch_books":
                def work():
                    res = drive.fetch_books()
                    self._call_js_threadsafe("window.onNativeDriveResponse", "fetch_books", res)
                self._run_bg(work)
            elif action == "drive_sync_book":
                def work():
                    res = drive.sync_book_map(
                        target_book_key=payload.get("bookKey", ""),
                        book_title=payload.get("bookTitle", ""),
                        characters=payload.get("characters", []),
                        relations=payload.get("relations", []),
                    )
                    self._call_js_threadsafe("window.onNativeDriveResponse", "sync_book", res)
                self._run_bg(work)

        def _pick_client_secret_dialog(self):
            dialog = Gtk.FileDialog()
            dialog.set_title("Selecionar client_secret.json do Google Cloud")
            json_filter = Gtk.FileFilter()
            json_filter.set_name("JSON (*.json)")
            json_filter.add_pattern("*.json")
            filters = Gio.ListStore.new(Gtk.FileFilter)
            filters.append(json_filter)
            dialog.set_filters(filters)

            def on_finish(dlg, res):
                try:
                    gfile = dlg.open_finish(res)
                    if gfile is None:
                        return
                    raw = Path(gfile.get_path()).read_text(encoding="utf-8")
                    ok, msg = drive.save_client_secret_content(raw)
                    self._call_js(
                        "window.onNativeDriveResponse",
                        "pick_secret",
                        {"ok": ok, "message": msg, "status": drive.get_status()},
                    )
                except GLib.Error:
                    pass
                except Exception as exc:
                    self._call_js("window.onNativeToast", f"Erro ao ler credencial: {exc}", True)

            dialog.open(self, None, on_finish)

        def _open_json_dialog(self):
            dialog = Gtk.FileDialog()
            dialog.set_title("Importar mapa de personagens (JSON)")
            json_filter = Gtk.FileFilter()
            json_filter.set_name("Mapas JSON (*.json)")
            json_filter.add_pattern("*.json")
            all_filter = Gtk.FileFilter()
            all_filter.set_name("Todos os arquivos")
            all_filter.add_pattern("*")

            filters = Gio.ListStore.new(Gtk.FileFilter)
            filters.append(json_filter)
            filters.append(all_filter)
            dialog.set_filters(filters)

            def on_finish(dlg, res):
                try:
                    gfile = dlg.open_finish(res)
                    if gfile is None:
                        return
                    path = Path(gfile.get_path())
                    raw = path.read_text(encoding="utf-8")
                    self.current_file_path = path
                    self._call_js("window.onNativeJsonLoaded", raw, path.name)
                except GLib.Error:
                    pass
                except Exception as exc:
                    self._call_js("window.onNativeToast", f"Erro ao abrir JSON: {exc}", True)

            dialog.open(self, None, on_finish)

        def _save_json_dialog(self, content: str, book_title: str):
            dialog = Gtk.FileDialog()
            dialog.set_title("Exportar mapa para Android (JSON)")
            dialog.set_initial_name(f"mapa-{slugify(book_title)}.json")
            if self.current_file_path and self.current_file_path.parent.exists():
                dialog.set_initial_folder(Gio.File.new_for_path(str(self.current_file_path.parent)))

            def on_finish(dlg, res):
                try:
                    gfile = dlg.save_finish(res)
                    if gfile is None:
                        return
                    path = Path(gfile.get_path())
                    path.write_text(content, encoding="utf-8")
                    self.current_file_path = path
                    self._call_js("window.onNativeToast", f"Exportado: {path.name}", False)
                except GLib.Error:
                    pass
                except Exception as exc:
                    self._call_js("window.onNativeToast", f"Erro ao salvar JSON: {exc}", True)

            dialog.save(self, None, on_finish)

        def _save_png_dialog(self, data_url: str, book_title: str):
            if "," not in data_url:
                self._call_js("window.onNativeToast", "Não foi possível gerar a imagem PNG.", True)
                return
            dialog = Gtk.FileDialog()
            dialog.set_title("Salvar imagem do mapa (PNG)")
            dialog.set_initial_name(f"mapa-{slugify(book_title)}.png")

            def on_finish(dlg, res):
                try:
                    gfile = dlg.save_finish(res)
                    if gfile is None:
                        return
                    path = Path(gfile.get_path())
                    raw_bytes = base64.b64decode(data_url.split(",", 1)[1])
                    path.write_bytes(raw_bytes)
                    self._call_js("window.onNativeToast", f"Imagem salva: {path.name}", False)
                except GLib.Error:
                    pass
                except Exception as exc:
                    self._call_js("window.onNativeToast", f"Erro ao salvar PNG: {exc}", True)

            dialog.save(self, None, on_finish)

    class EstanteMapaApplication(Gtk.Application):
        def __init__(self):
            super().__init__(application_id=APP_ID, flags=Gio.ApplicationFlags.NON_UNIQUE)

        def do_activate(self):
            win = EstanteMapaWindow(self)
            win.present()

    app = EstanteMapaApplication()
    sys.exit(app.run([]))


# ---------------------------------------------------------------------------
# Backend 2: Native Windows (or cross-platform) via pywebview (Edge WebView2)
# ---------------------------------------------------------------------------
def run_pywebview(initial_file: Path | None, drive: EstanteDriveSync) -> bool:
    try:
        import webview  # type: ignore
    except Exception:
        return False

    open_dialog_const = getattr(getattr(webview, "FileDialog", None), "OPEN", getattr(webview, "OPEN_DIALOG", 10))
    save_dialog_const = getattr(getattr(webview, "FileDialog", None), "SAVE", getattr(webview, "SAVE_DIALOG", 30))

    def _first_path(result) -> Path | None:
        if not result:
            return None
        if isinstance(result, str):
            return Path(result)
        return Path(result[0]) if len(result) > 0 else None

    window_ref = {"win": None}

    class EstantePyWebViewApi:
        def open_json(self):
            win = window_ref["win"]
            if not win:
                return None
            try:
                result = win.create_file_dialog(
                    open_dialog_const,
                    allow_multiple=False,
                    file_types=("Mapas JSON (*.json)", "Todos os arquivos (*.*)"),
                )
                path = _first_path(result)
                if not path:
                    return None
                return {"name": path.name, "content": path.read_text(encoding="utf-8")}
            except Exception:
                return None

        def save_json(self, content: str, book_title: str):
            win = window_ref["win"]
            if not win:
                return {"ok": False, "message": "Janela indisponível"}
            try:
                result = win.create_file_dialog(
                    save_dialog_const,
                    save_filename=f"mapa-{slugify(book_title)}.json",
                    file_types=("Mapas JSON (*.json)",),
                )
                path = _first_path(result)
                if not path:
                    return {"ok": False, "cancelled": True}
                path.write_text(content, encoding="utf-8")
                return {"ok": True, "message": f"Exportado: {path.name}"}
            except Exception as exc:
                return {"ok": False, "message": f"Erro ao salvar JSON: {exc}"}

        def save_png(self, data_url: str, book_title: str):
            win = window_ref["win"]
            if not win or "," not in data_url:
                return {"ok": False, "message": "Erro ao gerar PNG"}
            try:
                result = win.create_file_dialog(
                    save_dialog_const,
                    save_filename=f"mapa-{slugify(book_title)}.png",
                    file_types=("Imagem PNG (*.png)",),
                )
                path = _first_path(result)
                if not path:
                    return {"ok": False, "cancelled": True}
                path.write_bytes(base64.b64decode(data_url.split(",", 1)[1]))
                return {"ok": True, "message": f"Imagem salva: {path.name}"}
            except Exception as exc:
                return {"ok": False, "message": f"Erro ao salvar PNG: {exc}"}

        def push_adb(self, content: str, book_title: str):
            ok, msg = push_json_via_adb(content, book_title)
            return {"ok": ok, "message": msg}

        def drive_status(self):
            return drive.get_status()

        def drive_pick_secret(self):
            win = window_ref["win"]
            if not win:
                return {"ok": False, "message": "Janela indisponível", "status": drive.get_status()}
            try:
                result = win.create_file_dialog(
                    open_dialog_const,
                    allow_multiple=False,
                    file_types=("Google OAuth JSON (*.json)",),
                )
                path = _first_path(result)
                if not path:
                    return {"ok": False, "cancelled": True, "status": drive.get_status()}
                raw = path.read_text(encoding="utf-8")
                ok, msg = drive.save_client_secret_content(raw)
                return {"ok": ok, "message": msg, "status": drive.get_status()}
            except Exception as exc:
                return {"ok": False, "message": f"Erro ao ler credencial: {exc}", "status": drive.get_status()}

        def drive_sign_in(self):
            ok, msg, st = drive.sign_in()
            return {"ok": ok, "message": msg, "status": st}

        def drive_sign_out(self):
            return {"ok": True, "status": drive.sign_out()}

        def drive_fetch_books(self):
            return drive.fetch_books()

        def drive_sync_book(self, book_key: str, book_title: str, characters, relations):
            return drive.sync_book_map(book_key, book_title, characters, relations)

    try:
        api = EstantePyWebViewApi()
        win = webview.create_window(
            APP_TITLE,
            url=UI_INDEX.as_uri(),
            width=1320,
            height=840,
            js_api=api,
        )
        window_ref["win"] = win

        def on_loaded():
            try:
                st = json.dumps(drive.get_status(), ensure_ascii=False)
                win.evaluate_js(f'window.onNativeDriveResponse("status", {st});')
            except Exception:
                pass
            if initial_file and initial_file.is_file():
                try:
                    raw = initial_file.read_text(encoding="utf-8")
                    win.evaluate_js(
                        f"window.onNativeJsonLoaded({json.dumps(raw, ensure_ascii=False)}, {json.dumps(initial_file.name)});"
                    )
                except Exception:
                    pass

        win.events.loaded += on_loaded
        icon_path = str(ICON_ICO if platform.system() == "Windows" and ICON_ICO.exists() else ICON_PNG)
        webview.start(icon=icon_path if Path(icon_path).exists() else None)
        return True
    except Exception:
        return False


# ---------------------------------------------------------------------------
# Backend 3: Zero-dependency Local HTTP + Edge/Chrome App Window (Windows/Any)
# ---------------------------------------------------------------------------
def run_local_web_fallback(initial_file: Path | None, drive: EstanteDriveSync):
    initial_payload = None
    if initial_file and initial_file.is_file():
        initial_payload = {
            "name": initial_file.name,
            "content": initial_file.read_text(encoding="utf-8"),
        }

    class ThreadedTCPServer(socketserver.ThreadingMixIn, socketserver.TCPServer):
        daemon_threads = True

    allowed_origins: set[str] = set()

    class EstanteHandler(http.server.SimpleHTTPRequestHandler):
        def __init__(self, *args, **kwargs):
            # Serve ONLY the UI directory — never expose Python source files
            super().__init__(*args, directory=str(UI_DIR), **kwargs)

        def log_message(self, format, *args):
            pass

        def _send_json(self, obj, code=200):
            body = json.dumps(obj, ensure_ascii=False).encode("utf-8")
            self.send_response(code)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)

        def _read_json_body(self):
            try:
                length = int(self.headers.get("Content-Length", "0"))
            except ValueError:
                return None
            if length < 0 or length > 20 * 1024 * 1024:
                return None
            raw = self.rfile.read(length).decode("utf-8", errors="replace") if length > 0 else ""
            if not raw:
                return {}
            try:
                return json.loads(raw)
            except Exception:
                return None

        def _is_same_origin(self) -> bool:
            origin = self.headers.get("Origin")
            if not origin:
                return True
            return origin in allowed_origins

        def do_GET(self):
            if self.path == "/api/initial":
                self._send_json(initial_payload or {})
                return
            if self.path == "/api/drive/status":
                self._send_json(drive.get_status())
                return
            if self.path == "/api/drive/books":
                self._send_json(drive.fetch_books())
                return
            super().do_GET()

        def do_POST(self):
            if not self._is_same_origin():
                self.send_error(403, "Forbidden origin")
                return
            data = self._read_json_body()
            if data is None:
                self._send_json({"ok": False, "message": "JSON inválido"}, code=400)
                return
            if self.path == "/api/push-adb":
                ok, msg = push_json_via_adb(data.get("content", "{}"), data.get("bookTitle", "mapa"))
                self._send_json({"ok": ok, "message": msg})
                return
            if self.path == "/api/drive/secret":
                ok, msg = drive.save_client_secret_content(data.get("content", ""))
                self._send_json({"ok": ok, "message": msg, "status": drive.get_status()})
                return
            if self.path == "/api/drive/signin":
                ok, msg, st = drive.sign_in()
                self._send_json({"ok": ok, "message": msg, "status": st})
                return
            if self.path == "/api/drive/signout":
                self._send_json({"ok": True, "status": drive.sign_out()})
                return
            if self.path == "/api/drive/sync":
                res = drive.sync_book_map(
                    target_book_key=data.get("bookKey", ""),
                    book_title=data.get("bookTitle", ""),
                    characters=data.get("characters", []),
                    relations=data.get("relations", []),
                )
                self._send_json(res)
                return
            self.send_error(404)

    httpd = ThreadedTCPServer(("127.0.0.1", 0), EstanteHandler)
    port = httpd.server_address[1]
    allowed_origins.update({f"http://127.0.0.1:{port}", f"http://localhost:{port}"})
    url = f"http://127.0.0.1:{port}/index.html"

    thread = threading.Thread(target=httpd.serve_forever, daemon=True)
    thread.start()

    launched = False
    exited_early = False
    candidates = []
    if platform.system() == "Windows":
        candidates = [
            shutil.which("msedge"),
            r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
            r"C:\Program Files\Microsoft\Edge\Application\msedge.exe",
            shutil.which("chrome"),
            r"C:\Program Files\Google\Chrome\Application\chrome.exe",
        ]
    else:
        candidates = [shutil.which("chromium"), shutil.which("google-chrome"), shutil.which("brave-browser")]

    for browser in candidates:
        if browser and Path(browser).exists():
            try:
                import time as _time
                t0 = _time.monotonic()
                proc = subprocess.Popen([browser, f"--app={url}", "--window-size=1320,840"])
                launched = True
                proc.wait()
                # If browser delegated to an already-running instance and exited in <3s, keep server alive
                if (_time.monotonic() - t0) < 3.0:
                    exited_early = True
                break
            except Exception:
                pass

    if not launched or exited_early:
        if not launched:
            webbrowser.open(url)
        print(f"Estante Mapa rodando em {url} — pressione Ctrl+C para encerrar.")
        try:
            thread.join()
        except KeyboardInterrupt:
            pass

    httpd.shutdown()


def main():
    initial = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else None
    drive = EstanteDriveSync()
    if platform.system() == "Linux" and run_gtk4(initial, drive):
        return
    if run_pywebview(initial, drive):
        return
    run_local_web_fallback(initial, drive)


if __name__ == "__main__":
    main()
