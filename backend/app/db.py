from __future__ import annotations

from collections.abc import Iterator
import threading

import psycopg
from psycopg.rows import dict_row
from psycopg_pool import ConnectionPool

from app.config import get_settings

_pool: ConnectionPool | None = None
_pool_lock = threading.Lock()


def init_pool() -> ConnectionPool:
    global _pool
    with _pool_lock:
        if _pool is None:
            settings = get_settings()
            pool = ConnectionPool(
                conninfo=settings.database_url,
                min_size=1,
                max_size=10,
                max_idle=240,
                max_lifetime=1800,
                check=ConnectionPool.check_connection,
                kwargs={
                    "row_factory": dict_row,
                    "prepare_threshold": None,  # Requerido para Supabase Transaction Pooler (PgBouncer)
                    "keepalives": 1,
                    "keepalives_idle": 30,
                    "keepalives_interval": 10,
                    "keepalives_count": 3,
                },
                open=False,
            )
            try:
                pool.open(wait=True)
            except Exception:
                pool.close()
                raise
            _pool = pool
        return _pool


def close_pool() -> None:
    global _pool
    with _pool_lock:
        if _pool is not None:
            _pool.close()
            _pool = None


def get_conn() -> Iterator[psycopg.Connection]:
    pool = _pool
    if pool is None:
        pool = init_pool()
    with pool.connection() as conn:
        yield conn
