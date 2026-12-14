from __future__ import annotations

from collections.abc import AsyncIterator
from contextlib import asynccontextmanager
from typing import Annotated

from fastapi import Depends, FastAPI
from fastapi.middleware.cors import CORSMiddleware
import psycopg

from app.config import Settings, get_settings
from app.db import close_pool, get_conn, init_pool
from app.errors import register_exception_handlers
from app.routers.auth import router as auth_router
from app.routers.catalogo import router as catalogo_router
from app.routers.servicios import router as servicios_router


@asynccontextmanager
async def lifespan(_app: FastAPI) -> AsyncIterator[None]:
    init_pool()
    try:
        yield
    finally:
        close_pool()


def create_app() -> FastAPI:
    settings = get_settings()
    app = FastAPI(
        title="VeciDatoCL API (Demo TT1)",
        description=(
            "API REST mínima en FastAPI sobre PostgreSQL 16 / Supabase (schema.sql v1.1 intacto) "
            "para la demostración funcional de Trabajo de Título 1."
        ),
        version="0.1.0",
        lifespan=lifespan,
    )

    app.add_middleware(
        CORSMiddleware,
        allow_origins=settings.cors_origins_list,
        allow_credentials=True,
        allow_methods=["*"],
        allow_headers=["*"],
    )

    register_exception_handlers(app)
    app.include_router(auth_router)
    app.include_router(catalogo_router)
    app.include_router(servicios_router)

    @app.get("/health", tags=["Sistema"])
    def health(
        conn: Annotated[psycopg.Connection, Depends(get_conn)],
        cfg: Annotated[Settings, Depends(get_settings)],
    ) -> dict[str, str]:
        conn.execute("SELECT 1").fetchone()
        return {"status": "ok", "db": "ok", "auth_mode": cfg.auth_mode}

    return app


app = create_app()
