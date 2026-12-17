"""
Zero-dependency Google Drive REST API v3 + OAuth 2.0 PKCE sync client for Estante Desktop.
Uses ONLY Python standard library so it works out-of-the-box on both Windows and Linux.

Shares the exact same `estante_backup.json` file inside Google Drive's private
`appDataFolder` as the Estante Android app (requires a Desktop OAuth client created
inside the same Google Cloud Project as the Android OAuth client).
"""

import base64
import hashlib
import http.server
import json
import os
import platform
import secrets
import socketserver
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
import webbrowser
from pathlib import Path
from typing import Any

DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
DRIVE_BACKUP_FILENAME = "estante-backup.json"
OAUTH_AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth"
OAUTH_TOKEN_URL = "https://oauth2.googleapis.com/token"
DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
DRIVE_ABOUT_URL = "https://www.googleapis.com/drive/v3/about?fields=user(emailAddress)"


def get_config_dir() -> Path:
    if platform.system() == "Windows":
        base = Path(os.environ.get("APPDATA", Path.home() / "AppData" / "Roaming"))
        cfg = base / "EstanteMapa"
    else:
        base = Path(os.environ.get("XDG_CONFIG_HOME", Path.home() / ".config"))
        cfg = base / "estante-mapa"
    cfg.mkdir(parents=True, exist_ok=True)
    return cfg


def book_key(book: dict[str, Any]) -> str:
    isbn = (book.get("isbn") or "").replace("-", "").replace(" ", "").strip().upper()
    if len(isbn) in (10, 13):
        return f"isbn:{isbn}"
    title = (book.get("title") or "").strip().lower()
    authors = (book.get("authors") or "").strip().lower()
    return f"title:{title}|author:{authors}"


class EstanteDriveSync:
    def __init__(self):
        self.config_dir = get_config_dir()
        self.secret_path = self.config_dir / "client_secret.json"
        self.token_path = self.config_dir / "drive_token.json"
        self._lock = threading.Lock()
        self._last_sync_at: int | None = None

    def _load_client_config(self) -> dict[str, Any] | None:
        if not self.secret_path.is_file():
            return None
        try:
            raw = json.loads(self.secret_path.read_text(encoding="utf-8"))
            cfg = raw.get("installed") or raw.get("web") or raw
            if not cfg.get("client_id"):
                return None
            return cfg
        except Exception:
            return None

    def _load_token(self) -> dict[str, Any] | None:
        if not self.token_path.is_file():
            return None
        try:
            return json.loads(self.token_path.read_text(encoding="utf-8"))
        except Exception:
            return None

    def _chmod_private(self, path: Path):
        if os.name != "nt":
            try:
                os.chmod(path, 0o600)
            except Exception:
                pass

    def _save_token(self, token_data: dict[str, Any]):
        self.token_path.write_text(
            json.dumps(token_data, indent=2, ensure_ascii=False),
            encoding="utf-8",
        )
        self._chmod_private(self.token_path)

    def save_client_secret_content(self, raw_json: str) -> tuple[bool, str]:
        try:
            parsed = json.loads(raw_json)
            cfg = parsed.get("installed") or parsed.get("web") or parsed
            if not isinstance(cfg, dict) or not cfg.get("client_id"):
                return False, "Arquivo inválido: não contém 'client_id' do Google OAuth."
            self.secret_path.write_text(raw_json, encoding="utf-8")
            self._chmod_private(self.secret_path)
            return True, "Credencial client_secret.json salva com sucesso!"
        except Exception as exc:
            return False, f"JSON inválido: {exc}"

    def get_status(self) -> dict[str, Any]:
        cfg = self._load_client_config()
        tok = self._load_token()
        has_valid_token = bool(
            tok and (
                tok.get("refresh_token")
                or (tok.get("access_token") and int(tok.get("expires_at", 0)) > int(time.time()))
            )
        )
        connected = bool(cfg and has_valid_token)
        return {
            "hasClientSecret": cfg is not None,
            "connected": connected,
            "email": (tok or {}).get("email"),
            "lastSyncAt": self._last_sync_at,
            "configDir": str(self.config_dir),
        }

    def sign_out(self) -> dict[str, Any]:
        if self.token_path.exists():
            self.token_path.unlink(missing_ok=True)
        self._last_sync_at = None
        return self.get_status()

    def sign_in(self, timeout_seconds: int = 180) -> tuple[bool, str, dict[str, Any]]:
        cfg = self._load_client_config()
        if not cfg:
            return False, "Selecione primeiro o arquivo client_secret.json do Google Cloud.", self.get_status()

        client_id = cfg["client_id"]
        client_secret = cfg.get("client_secret", "")

        # PKCE S256 verifier + challenge
        code_verifier = base64.urlsafe_b64encode(secrets.token_bytes(32)).rstrip(b"=").decode("ascii")
        code_challenge = (
            base64.urlsafe_b64encode(hashlib.sha256(code_verifier.encode("ascii")).digest())
            .rstrip(b"=")
            .decode("ascii")
        )
        state_token = secrets.token_urlsafe(16)

        result_box: dict[str, Any] = {"code": None, "error": None}
        done_event = threading.Event()

        class CallbackHandler(http.server.BaseHTTPRequestHandler):
            def log_message(self, format, *args):
                pass

            def do_GET(self):
                parsed = urllib.parse.urlparse(self.path)
                if parsed.path not in ("", "/"):
                    self.send_response(404)
                    self.end_headers()
                    return
                qs = urllib.parse.parse_qs(parsed.query)
                if qs.get("state", [None])[0] != state_token:
                    result_box["error"] = "Estado OAuth inválido."
                elif "error" in qs:
                    result_box["error"] = qs["error"][0]
                elif "code" in qs:
                    result_box["code"] = qs["code"][0]
                else:
                    result_box["error"] = "Código de autorização ausente."

                ok = result_box["code"] is not None
                html = (
                    "<html><body style='font-family:system-ui;background:#141924;color:#f8faff;"
                    "display:flex;align-items:center;justify-content:center;height:100vh;margin:0'>"
                    "<div style='background:#202838;border:1px solid #4e5f7e;border-radius:16px;padding:28px 36px;text-align:center'>"
                    f"<h2>{'Conectado ao Google Drive!' if ok else 'Falha na autorização'}</h2>"
                    "<p style='color:#c4d0e5'>Você já pode fechar esta aba e voltar para o Estante.</p>"
                    "</div></body></html>"
                ).encode("utf-8")
                self.send_response(200)
                self.send_header("Content-Type", "text/html; charset=utf-8")
                self.send_header("Content-Length", str(len(html)))
                self.end_headers()
                self.wfile.write(html)
                done_event.set()

        httpd = socketserver.TCPServer(("127.0.0.1", 0), CallbackHandler)
        port = httpd.server_address[1]
        redirect_uri = f"http://127.0.0.1:{port}"
        srv_thread = threading.Thread(target=httpd.serve_forever, daemon=True)
        srv_thread.start()

        params = urllib.parse.urlencode(
            {
                "client_id": client_id,
                "redirect_uri": redirect_uri,
                "response_type": "code",
                "scope": DRIVE_APPDATA_SCOPE,
                "access_type": "offline",
                "prompt": "consent",
                "state": state_token,
                "code_challenge": code_challenge,
                "code_challenge_method": "S256",
            }
        )
        webbrowser.open(f"{OAUTH_AUTH_URL}?{params}")

        finished = done_event.wait(timeout=timeout_seconds)
        httpd.shutdown()
        httpd.server_close()

        if not finished:
            return False, "Tempo esgotado aguardando o login no navegador.", self.get_status()
        if result_box["error"]:
            return False, f"Autorização cancelada ou recusada: {result_box['error']}", self.get_status()

        # Exchange code for tokens
        token_payload = {
            "client_id": client_id,
            "code": result_box["code"],
            "code_verifier": code_verifier,
            "grant_type": "authorization_code",
            "redirect_uri": redirect_uri,
        }
        if client_secret:
            token_payload["client_secret"] = client_secret

        try:
            tok_resp = self._post_form(OAUTH_TOKEN_URL, token_payload)
        except Exception as exc:
            return False, f"Erro ao obter token do Google: {exc}", self.get_status()

        access_token = tok_resp.get("access_token")
        if not access_token:
            return False, "Google não retornou access_token.", self.get_status()

        expires_in = int(tok_resp.get("expires_in", 3600))
        email = self._fetch_email(access_token)
        prev_tok = self._load_token() or {}
        token_data = {
            "access_token": access_token,
            "refresh_token": tok_resp.get("refresh_token") or prev_tok.get("refresh_token"),
            "expires_at": int(time.time()) + expires_in - 60,
            "email": email,
        }
        self._save_token(token_data)
        return True, f"Conectado como {email or 'Google Drive'}!", self.get_status()

    def _get_valid_access_token(self, force_refresh: bool = False) -> str:
        cfg = self._load_client_config()
        tok = self._load_token()
        if not cfg or not tok:
            raise RuntimeError("Não conectado ao Google Drive.")

        now = int(time.time())
        if not force_refresh and tok.get("access_token") and int(tok.get("expires_at", 0)) > now:
            return tok["access_token"]

        refresh_token = tok.get("refresh_token")
        if not refresh_token:
            raise RuntimeError("Sessão expirada. Faça login novamente no Google Drive.")

        payload = {
            "client_id": cfg["client_id"],
            "refresh_token": refresh_token,
            "grant_type": "refresh_token",
        }
        if cfg.get("client_secret"):
            payload["client_secret"] = cfg["client_secret"]

        refreshed = self._post_form(OAUTH_TOKEN_URL, payload)
        new_token = refreshed.get("access_token")
        if not new_token:
            raise RuntimeError("Falha ao renovar token do Google Drive.")

        tok["access_token"] = new_token
        if refreshed.get("refresh_token"):
            tok["refresh_token"] = refreshed["refresh_token"]
        tok["expires_at"] = now + int(refreshed.get("expires_in", 3600)) - 60
        self._save_token(tok)
        return new_token

    def _post_form(self, url: str, data: dict[str, str]) -> dict[str, Any]:
        encoded = urllib.parse.urlencode(data).encode("utf-8")
        req = urllib.request.Request(
            url,
            data=encoded,
            headers={"Content-Type": "application/x-www-form-urlencoded"},
            method="POST",
        )
        try:
            with urllib.request.urlopen(req, timeout=20) as resp:
                return json.loads(resp.read().decode("utf-8"))
        except urllib.error.HTTPError as err:
            body = err.read().decode("utf-8", errors="ignore")
            raise RuntimeError(f"HTTP {err.code}: {body[:220]}")

    def _fetch_email(self, access_token: str) -> str | None:
        try:
            req = urllib.request.Request(
                DRIVE_ABOUT_URL,
                headers={"Authorization": f"Bearer {access_token}"},
            )
            with urllib.request.urlopen(req, timeout=15) as resp:
                data = json.loads(resp.read().decode("utf-8"))
                return (data.get("user") or {}).get("emailAddress")
        except Exception:
            return None

    def _find_backup_file_id(self, access_token: str) -> str | None:
        query = urllib.parse.quote(f"name='{DRIVE_BACKUP_FILENAME}' and trashed=false", safe="")
        url = (
            f"{DRIVE_FILES_URL}?spaces=appDataFolder&q={query}"
            f"&orderBy=modifiedTime%20desc&fields=files(id,name,modifiedTime)&pageSize=1"
        )
        req = urllib.request.Request(url, headers={"Authorization": f"Bearer {access_token}"})
        with urllib.request.urlopen(req, timeout=20) as resp:
            data = json.loads(resp.read().decode("utf-8"))
            files = data.get("files") or []
            return files[0]["id"] if files else None

    def _download_backup(self, access_token: str) -> tuple[str | None, dict[str, Any] | None]:
        file_id = self._find_backup_file_id(access_token)
        if not file_id:
            return None, None
        url = f"{DRIVE_FILES_URL}/{file_id}?alt=media"
        req = urllib.request.Request(url, headers={"Authorization": f"Bearer {access_token}"})
        with urllib.request.urlopen(req, timeout=25) as resp:
            raw = resp.read().decode("utf-8")
            return file_id, json.loads(raw)

    def _upload_backup(self, access_token: str, file_id: str | None, backup_dict: dict[str, Any]):
        content_bytes = json.dumps(backup_dict, indent=2, ensure_ascii=False).encode("utf-8")
        if file_id:
            url = f"{DRIVE_UPLOAD_URL}/{file_id}?uploadType=media"
            req = urllib.request.Request(
                url,
                data=content_bytes,
                headers={
                    "Authorization": f"Bearer {access_token}",
                    "Content-Type": "application/json; charset=utf-8",
                },
                method="PATCH",
            )
            with urllib.request.urlopen(req, timeout=30) as resp:
                resp.read()
        else:
            boundary = "estante_desktop_boundary_7f3a"
            meta = json.dumps(
                {"name": DRIVE_BACKUP_FILENAME, "parents": ["appDataFolder"]},
                ensure_ascii=False,
            ).encode("utf-8")
            body = (
                f"--{boundary}\r\n"
                "Content-Type: application/json; charset=UTF-8\r\n\r\n"
            ).encode("utf-8") + meta + (
                f"\r\n--{boundary}\r\n"
                "Content-Type: application/json; charset=UTF-8\r\n\r\n"
            ).encode("utf-8") + content_bytes + f"\r\n--{boundary}--\r\n".encode("utf-8")

            url = f"{DRIVE_UPLOAD_URL}?uploadType=multipart"
            req = urllib.request.Request(
                url,
                data=body,
                headers={
                    "Authorization": f"Bearer {access_token}",
                    "Content-Type": f"multipart/related; boundary={boundary}",
                },
                method="POST",
            )
            with urllib.request.urlopen(req, timeout=30) as resp:
                resp.read()

    def fetch_books(self) -> dict[str, Any]:
        with self._lock:
            try:
                token = self._get_valid_access_token()
                file_id, backup = self._download_backup(token)
                self._last_sync_at = int(time.time() * 1000)
                if not backup:
                    return {
                        "ok": True,
                        "books": [],
                        "message": "Nenhum backup encontrado ainda no Google Drive. Faça um backup pelo celular primeiro.",
                        "status": self.get_status(),
                    }
                books_out = []
                for b in backup.get("books") or []:
                    books_out.append(
                        {
                            "key": book_key(b),
                            "title": b.get("title", "Sem título"),
                            "authors": b.get("authors", ""),
                            "characters": b.get("characters") or [],
                            "relations": b.get("characterRelations") or [],
                            "updatedAt": b.get("updatedAt", 0),
                        }
                    )
                return {
                    "ok": True,
                    "books": books_out,
                    "status": self.get_status(),
                }
            except Exception as exc:
                return {"ok": False, "message": str(exc), "status": self.get_status()}

    def sync_book_map(
        self,
        target_book_key: str,
        book_title: str,
        characters: list[dict[str, Any]],
        relations: list[dict[str, Any]],
    ) -> dict[str, Any]:
        """
        Safely downloads the latest `estante_backup.json` from Drive, updates ONLY the target book's
        characters & characterRelations (bumping updatedAt), and uploads back to the same fileId.
        """
        with self._lock:
            try:
                token = self._get_valid_access_token()
                try:
                    file_id, backup = self._download_backup(token)
                except urllib.error.HTTPError as err:
                    if err.code == 401:
                        token = self._get_valid_access_token(force_refresh=True)
                        file_id, backup = self._download_backup(token)
                    else:
                        raise
                if not backup:
                    return {
                        "ok": False,
                        "message": "Backup não encontrado no Drive. Salve um backup no celular primeiro.",
                        "status": self.get_status(),
                    }

                books = backup.get("books") or []
                matched_book = None
                if target_book_key:
                    for b in books:
                        if book_key(b) == target_book_key:
                            matched_book = b
                            break
                if matched_book is None and not target_book_key:
                    norm_title = book_title.strip().lower()
                    for b in books:
                        if (b.get("title") or "").strip().lower() == norm_title:
                            matched_book = b
                            break

                if matched_book is None:
                    return {
                        "ok": False,
                        "message": f"Livro '{book_title}' não encontrado no backup do Drive.",
                        "status": self.get_status(),
                    }

                now_ms = int(time.time() * 1000)
                matched_book["characters"] = characters
                matched_book["characterRelations"] = relations
                matched_book["characterMapUpdatedAt"] = now_ms
                matched_book["updatedAt"] = now_ms
                backup["exportedAt"] = now_ms

                self._upload_backup(token, file_id, backup)
                self._last_sync_at = now_ms
                return {
                    "ok": True,
                    "syncedBookKey": book_key(matched_book),
                    "message": f"Sincronizado com o Drive ({len(characters)} personagens, {len(relations)} relações).",
                    "status": self.get_status(),
                }
            except Exception as exc:
                return {"ok": False, "message": f"Erro ao sincronizar com Drive: {exc}", "status": self.get_status()}
