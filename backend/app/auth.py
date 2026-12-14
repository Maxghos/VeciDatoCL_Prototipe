from __future__ import annotations

from dataclasses import dataclass
from datetime import UTC, datetime, timedelta
from functools import lru_cache
import threading
from typing import Annotated
from uuid import UUID

from fastapi import Depends
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
import httpx
import jwt
from jwt import PyJWKClient
from jwt.exceptions import InvalidTokenError, PyJWKClientConnectionError, PyJWTError
import psycopg

from app.config import Settings, get_settings
from app.db import get_conn
from app.errors import ApiError

bearer_scheme = HTTPBearer(auto_error=False)

_http_client_lock = threading.Lock()
_http_client: httpx.Client | None = None


def _get_http_client() -> httpx.Client:
    global _http_client
    with _http_client_lock:
        if _http_client is None or _http_client.is_closed:
            _http_client = httpx.Client(timeout=15.0)
        return _http_client


def close_http_client() -> None:
    global _http_client
    with _http_client_lock:
        if _http_client is not None and not _http_client.is_closed:
            _http_client.close()
        _http_client = None


@dataclass(frozen=True)
class Actor:
    id: UUID
    rol: str
    nombre_visible: str
    estado: str


@lru_cache(maxsize=4)
def _get_jwk_client(jwks_url: str) -> PyJWKClient:
    return PyJWKClient(jwks_url, timeout=10)


def _fetch_actor_by_id(conn: psycopg.Connection, user_id: UUID) -> Actor:
    row = conn.execute(
        """
        SELECT id, rol::text AS rol, nombre_visible, estado::text AS estado
        FROM perfiles
        WHERE id = %s
        """,
        (user_id,),
    ).fetchone()
    if row is None:
        raise ApiError(401, "NO_AUTENTICADO", "La cuenta autenticada no posee un perfil válido.")
    if row["estado"] != "activo":
        raise ApiError(403, "PROHIBIDO", "La cuenta no se encuentra activa.")
    return Actor(
        id=row["id"],
        rol=row["rol"],
        nombre_visible=row["nombre_visible"],
        estado=row["estado"],
    )


def authenticate_password(
    email: str, password: str, conn: psycopg.Connection, settings: Settings
) -> dict[str, str]:
    if settings.auth_mode == "local":
        row = conn.execute(
            """
            SELECT id, email
            FROM auth.users
            WHERE lower(email) = lower(%s)
              AND encrypted_password = crypt(%s, encrypted_password)
            """,
            (email.strip(), password),
        ).fetchone()
        if row is None:
            raise ApiError(401, "NO_AUTENTICADO", "Correo o contraseña inválidos.")

        user_id: UUID = row["id"]
        now = datetime.now(UTC)
        payload = {
            "sub": str(user_id),
            "email": row["email"],
            "role": "authenticated",
            "iat": int(now.timestamp()),
            "exp": int((now + timedelta(hours=1)).timestamp()),
        }
        access_token = jwt.encode(payload, settings.local_jwt_secret, algorithm="HS256")
    else:
        if not settings.supabase_url or not settings.supabase_anon_key:
            raise ApiError(
                500,
                "CONFIGURACION_INVALIDA",
                "Faltan SUPABASE_URL o SUPABASE_ANON_KEY en el servidor.",
            )
        url = f"{settings.supabase_url.rstrip('/')}/auth/v1/token?grant_type=password"
        try:
            resp = _get_http_client().post(
                url,
                headers={
                    "apikey": settings.supabase_anon_key,
                    "Content-Type": "application/json",
                },
                json={"email": email.strip(), "password": password},
            )
        except httpx.HTTPError as exc:
            raise ApiError(
                503,
                "AUTH_NO_DISPONIBLE",
                "No fue posible conectar con el servicio de autenticación.",
            ) from exc

        if resp.status_code in (400, 401, 422):
            raise ApiError(401, "NO_AUTENTICADO", "Correo o contraseña inválidos.")
        if resp.status_code >= 400:
            raise ApiError(
                502,
                "AUTH_NO_DISPONIBLE",
                "Error inesperado en el servicio de autenticación.",
            )

        try:
            data = resp.json()
            if not isinstance(data, dict):
                raise ValueError("Respuesta JSON no es un objeto.")
            access_token = data.get("access_token") or ""
            user_obj = data["user"]
            if not isinstance(user_obj, dict):
                raise TypeError("Campo user inválido.")
            raw_uid = user_obj["id"]
            if not isinstance(access_token, str) or not access_token or not raw_uid:
                raise ValueError("Respuesta de autenticación incompleta.")
            user_id = UUID(raw_uid) if isinstance(raw_uid, str) else UUID(str(raw_uid))
        except (ValueError, TypeError, KeyError) as exc:
            raise ApiError(
                502,
                "AUTH_NO_DISPONIBLE",
                "Respuesta de autenticación inválida.",
            ) from exc

    actor = _fetch_actor_by_id(conn, user_id)
    return {
        "access_token": access_token,
        "token_type": "bearer",
        "user_id": str(actor.id),
        "rol": actor.rol,
        "nombre_visible": actor.nombre_visible,
    }


def verify_jwt(token: str, settings: Settings) -> UUID:
    try:
        if settings.auth_mode == "local":
            claims = jwt.decode(
                token,
                settings.local_jwt_secret,
                algorithms=["HS256"],
                options={"verify_aud": False, "require": ["exp", "sub"]},
            )
        else:
            header = jwt.get_unverified_header(token)
            alg = header.get("alg")
            if alg == "HS256":
                if settings.supabase_jwt_secret:
                    claims = jwt.decode(
                        token,
                        settings.supabase_jwt_secret,
                        algorithms=["HS256"],
                        options={"verify_aud": False, "require": ["exp", "sub"]},
                    )
                else:
                    # Fallback seguro contra GoTrue /user cuando no se configuró SUPABASE_JWT_SECRET
                    if not settings.supabase_url or not settings.supabase_anon_key:
                        raise ApiError(401, "NO_AUTENTICADO", "Token inválido.")
                    resp = _get_http_client().get(
                        f"{settings.supabase_url.rstrip('/')}/auth/v1/user",
                        headers={
                            "apikey": settings.supabase_anon_key,
                            "Authorization": f"Bearer {token}",
                        },
                        timeout=10.0,
                    )
                    if resp.status_code >= 500:
                        raise ApiError(
                            503,
                            "AUTH_NO_DISPONIBLE",
                            "No fue posible verificar la autenticación con el servidor.",
                        )
                    if resp.status_code != 200:
                        raise ApiError(401, "NO_AUTENTICADO", "Token inválido o expirado.")
                    try:
                        user_data = resp.json()
                        if not isinstance(user_data, dict):
                            raise TypeError("Respuesta JSON inválida.")
                        claims = {"sub": user_data.get("id")}
                    except (ValueError, TypeError, KeyError) as exc:
                        raise ApiError(
                            502,
                            "AUTH_NO_DISPONIBLE",
                            "Respuesta de autenticación inválida.",
                        ) from exc
            elif alg in ("ES256", "RS256"):
                if not settings.supabase_url:
                    raise ApiError(401, "NO_AUTENTICADO", "Token inválido.")
                jwks_url = f"{settings.supabase_url.rstrip('/')}/auth/v1/.well-known/jwks.json"
                jwk_client = _get_jwk_client(jwks_url)
                signing_key = jwk_client.get_signing_key_from_jwt(token)
                claims = jwt.decode(
                    token,
                    signing_key.key,
                    algorithms=[alg],
                    options={"verify_aud": False, "require": ["exp", "sub"]},
                )
            else:
                raise ApiError(401, "NO_AUTENTICADO", "Algoritmo de token no permitido.")

        sub = claims.get("sub")
        if not sub:
            raise ApiError(401, "NO_AUTENTICADO", "Token sin identificador de sujeto (sub).")
        return UUID(str(sub))
    except ApiError:
        raise
    except (PyJWKClientConnectionError, httpx.HTTPError) as exc:
        raise ApiError(
            503,
            "AUTH_NO_DISPONIBLE",
            "No fue posible verificar la autenticación con el servidor.",
        ) from exc
    except (PyJWTError, InvalidTokenError, ValueError) as exc:
        raise ApiError(401, "NO_AUTENTICADO", "Token inválido o expirado.") from exc


def get_current_actor(
    credentials: Annotated[HTTPAuthorizationCredentials | None, Depends(bearer_scheme)],
    conn: Annotated[psycopg.Connection, Depends(get_conn)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> Actor:
    if credentials is None or credentials.scheme.lower() != "bearer" or not credentials.credentials:
        raise ApiError(401, "NO_AUTENTICADO", "Falta el token de autenticación Bearer.")
    user_id = verify_jwt(credentials.credentials, settings)
    return _fetch_actor_by_id(conn, user_id)
