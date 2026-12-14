#!/usr/bin/env python3
"""
Estante — Mapa de Personagens (Linux Desktop Studio)
Native GTK 4 + WebKit 6.0 desktop application for creating and editing
100% Android-compatible Estante character relationship maps.
"""

import base64
import json
import os
import re
import subprocess
import sys
from pathlib import Path

import gi

gi.require_version("Gtk", "4.0")
gi.require_version("WebKit", "6.0")
from gi.repository import Gio, GLib, Gtk, WebKit  # noqa: E402

APP_ID = "com.carlos.estante.mapa"
BASE_DIR = Path(__file__).resolve().parent
UI_INDEX = BASE_DIR / "ui" / "index.html"


def slugify(text: str) -> str:
    slug = re.sub(r"[^a-z0-9]+", "-", (text or "mapa").lower()).strip("-")
    return slug or "mapa"


class EstanteMapaWindow(Gtk.ApplicationWindow):
    def __init__(self, app: Gtk.Application, initial_file: Path | None = None):
        super().__init__(application=app, title="Estante — Mapa de Personagens")
        self.set_default_size(1280, 820)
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
        if load_event == WebKit.LoadEvent.FINISHED and self.initial_file:
            path = self.initial_file
            self.initial_file = None
            if path.is_file():
                try:
                    raw = path.read_text(encoding="utf-8")
                    self._call_js("window.onNativeJsonLoaded", raw, path.name)
                except Exception as exc:
                    self._call_js("window.onNativeToast", f"Erro ao abrir arquivo: {exc}", True)

    def _call_js(self, fn_name: str, *args):
        serialized = ", ".join(json.dumps(arg, ensure_ascii=False) for arg in args)
        self.webview.evaluate_javascript(f"{fn_name}({serialized});", -1, None, None, None, None, None)

    def _on_js_message(self, _manager, js_result):
        try:
            raw_msg = js_result.to_string()
            payload = json.loads(raw_msg)
        except Exception as exc:
            print(f"[EstanteMapa] Invalid JS message: {exc}", file=sys.stderr)
            return

        action = payload.get("action")
        if action == "open_json":
            self._open_json_dialog()
        elif action == "save_json":
            self._save_json_dialog(
                payload.get("content", "{}"),
                payload.get("bookTitle", "mapa"),
            )
        elif action == "save_png":
            self._save_png_dialog(
                payload.get("dataUrl", ""),
                payload.get("bookTitle", "mapa"),
            )
        elif action == "push_adb":
            self._push_to_phone_adb(
                payload.get("content", "{}"),
                payload.get("bookTitle", "mapa"),
            )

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
        default_name = f"mapa-{slugify(book_title)}.json"
        dialog.set_initial_name(default_name)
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

    def _push_to_phone_adb(self, content: str, book_title: str):
        filename = f"mapa-{slugify(book_title)}.json"
        tmp_path = Path("/tmp") / filename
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
                self._call_js(
                    "window.onNativeToast",
                    "Nenhum celular conectado via USB/ADB. Use 'Exportar JSON' para salvar no PC.",
                    True,
                )
                return

            target = devices[0]
            dest = f"/sdcard/Download/{filename}"
            res = subprocess.run(
                ["adb", "-s", target, "push", str(tmp_path), dest],
                capture_output=True,
                text=True,
                timeout=15,
            )
            if res.returncode == 0:
                self._call_js(
                    "window.onNativeToast",
                    f"Enviado para Downloads do celular: {filename}",
                    False,
                )
            else:
                err = (res.stderr or res.stdout).strip()
                self._call_js("window.onNativeToast", f"Erro ADB: {err}", True)
        except FileNotFoundError:
            self._call_js(
                "window.onNativeToast",
                "ADB não encontrado no sistema. Use 'Exportar JSON' para salvar no PC.",
                True,
            )
        except Exception as exc:
            self._call_js("window.onNativeToast", f"Erro ao enviar para o celular: {exc}", True)


class EstanteMapaApplication(Gtk.Application):
    def __init__(self, initial_file: Path | None = None):
        super().__init__(application_id=APP_ID, flags=Gio.ApplicationFlags.NON_UNIQUE)
        self.initial_file = initial_file

    def do_activate(self):
        win = EstanteMapaWindow(self, initial_file=self.initial_file)
        win.present()


def main():
    initial = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else None
    app = EstanteMapaApplication(initial_file=initial)
    sys.exit(app.run([]))


if __name__ == "__main__":
    main()
