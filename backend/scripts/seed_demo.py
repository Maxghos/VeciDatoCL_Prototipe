#!/usr/bin/env python3
"""
Script idempotente para inicializar el esquema (en modo local) y poblar datos de demo
de VeciDatoCL en PostgreSQL 16 (local o Supabase Cloud).
"""

from __future__ import annotations

import argparse
import os
from pathlib import Path
import sys

import httpx
import psycopg

BACKEND_DIR = Path(__file__).resolve().parents[1]
SQL_DIR = BACKEND_DIR / "sql"

DEMO_EMAILS = [
    "cliente.a@demo.vecidato.cl",
    "prestador.b@demo.vecidato.cl",
    "tercero.c@demo.vecidato.cl",
    "admin@demo.vecidato.cl",
    "prestador.carpinteria@demo.vecidato.cl",
    "prestador.pintura@demo.vecidato.cl",
]


def load_env_file(env_path: Path) -> None:
    if not env_path.is_file():
        return
    for raw_line in env_path.read_text(encoding="utf-8").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, value = line.split("=", 1)
        key = key.strip()
        value = value.strip().strip('"').strip("'")
        os.environ.setdefault(key, value)


def ensure_local_users(conn: psycopg.Connection, password: str) -> None:
    for email in DEMO_EMAILS:
        conn.execute(
            """
            INSERT INTO auth.users (email, encrypted_password)
            VALUES (%s, crypt(%s, gen_salt('bf')))
            ON CONFLICT (email) DO NOTHING
            """,
            (email, password),
        )


def ensure_supabase_users(supabase_url: str, service_role_key: str, password: str) -> None:
    base = supabase_url.rstrip("/")
    headers = {
        "apikey": service_role_key,
        "Authorization": f"Bearer {service_role_key}",
        "Content-Type": "application/json",
    }
    existing_emails: set[str] = set()
    with httpx.Client(timeout=20.0) as client:
        page = 1
        while True:
            resp = client.get(
                f"{base}/auth/v1/admin/users",
                params={"page": page, "per_page": 200},
                headers=headers,
            )
            resp.raise_for_status()
            payload = resp.json()
            users = payload.get("users", []) if isinstance(payload, dict) else []
            for user in users:
                email = (user.get("email") or "").strip().lower()
                if email:
                    existing_emails.add(email)
            if len(users) < 200:
                break
            page += 1

        for email in DEMO_EMAILS:
            if email.lower() in existing_emails:
                print(f"[auth] Usuario ya existe en Supabase Auth: {email}")
                continue
            resp = client.post(
                f"{base}/auth/v1/admin/users",
                headers=headers,
                json={
                    "email": email,
                    "password": password,
                    "email_confirm": True,
                },
            )
            if resp.status_code in (200, 201):
                print(f"[auth] Usuario creado en Supabase Auth: {email}")
            elif resp.status_code == 422 and "already" in resp.text.lower():
                print(f"[auth] Usuario ya registrado en Supabase Auth: {email}")
            else:
                raise RuntimeError(
                    f"Error al crear usuario {email} en Supabase Auth "
                    f"({resp.status_code}): {resp.text}"
                )


def verify_seed(conn: psycopg.Connection) -> None:
    counts = {}
    for label, query in [
        ("oficios", "SELECT count(*) FROM oficios"),
        ("sectores", "SELECT count(*) FROM sectores"),
        ("perfiles", "SELECT count(*) FROM perfiles"),
        ("prestadores_publicos", "SELECT count(*) FROM v_prestadores_publicos"),
    ]:
        row = conn.execute(query).fetchone()
        counts[label] = row[0] if row else 0

    cols_rows = conn.execute(
        """
        SELECT column_name
        FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = 'v_prestadores_publicos'
        ORDER BY ordinal_position
        """
    ).fetchall()
    view_cols = [r[0] for r in cols_rows]
    if "telefono_e164" in view_cols:
        raise AssertionError("v_prestadores_publicos NO debe exponer telefono_e164")

    print(
        f"[ok] Seed verificado -> oficios={counts['oficios']}, "
        f"sectores={counts['sectores']}, perfiles={counts['perfiles']}, "
        f"prestadores_publicos={counts['prestadores_publicos']}"
    )
    print(f"[ok] Columnas públicas v_prestadores_publicos: {', '.join(view_cols)}")


def main() -> int:
    load_env_file(BACKEND_DIR / ".env")

    parser = argparse.ArgumentParser(description="Seed idempotente de VeciDatoCL Demo TT1")
    parser.add_argument(
        "--mode",
        choices=["local", "supabase"],
        default=os.getenv("AUTH_MODE", "local"),
        help="Modo de ejecución: local (Docker Postgres) o supabase (Supabase Cloud)",
    )
    parser.add_argument(
        "--init-schema",
        action="store_true",
        help="Solo modo local: aplica local_auth_shim.sql y schema.sql si aún no existe",
    )
    args = parser.parse_args()

    database_url = os.getenv("DATABASE_URL")
    if not database_url:
        print("[error] Falta variable de entorno DATABASE_URL", file=sys.stderr)
        return 1

    demo_password = os.getenv("DEMO_USER_PASSWORD", "DemoVeciDato2026!")

    if args.mode == "supabase":
        supabase_url = os.getenv("SUPABASE_URL", "")
        service_role_key = os.getenv("SUPABASE_SERVICE_ROLE_KEY", "")
        if not supabase_url or not service_role_key:
            print(
                "[error] En modo supabase debes definir SUPABASE_URL y SUPABASE_SERVICE_ROLE_KEY",
                file=sys.stderr,
            )
            return 1
        ensure_supabase_users(supabase_url, service_role_key, demo_password)

    with psycopg.connect(database_url, autocommit=True, prepare_threshold=None) as conn:
        if args.mode == "local":
            if args.init_schema:
                shim_sql = (SQL_DIR / "local_auth_shim.sql").read_text(encoding="utf-8")
                conn.execute(shim_sql)
                exists_row = conn.execute(
                    "SELECT to_regclass('public.oficios') IS NOT NULL"
                ).fetchone()
                if not exists_row or not exists_row[0]:
                    schema_sql = (SQL_DIR / "schema.sql").read_text(encoding="utf-8")
                    conn.execute(schema_sql)
                    print("[schema] schema.sql aplicado en PostgreSQL local")
                else:
                    print("[schema] Esquema ya presente en PostgreSQL local; se conserva intacto")
            ensure_local_users(conn, demo_password)
        elif args.init_schema:
            print("[info] --init-schema ignorado en modo supabase (ejecutar schema.sql en SQL Editor)")

        seed_sql = (SQL_DIR / "seed_demo.sql").read_text(encoding="utf-8")
        conn.execute(seed_sql)
        verify_seed(conn)

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
