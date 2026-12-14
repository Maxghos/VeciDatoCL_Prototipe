from __future__ import annotations

from typing import Annotated

from fastapi import APIRouter, Depends
import psycopg
from pydantic import BaseModel, Field, field_validator

from app.auth import Actor, get_current_actor
from app.db import get_conn
from app.errors import ApiError, ErrorResponse

router = APIRouter(prefix="/v1/perfil/prestador", tags=["Perfil del prestador"])


class PerfilPrestadorIn(BaseModel):
    nombre_visible: str = Field(min_length=2, max_length=60)
    telefono: str | None = Field(default=None, pattern=r"^\+569[0-9]{8}$")
    descripcion: str | None = Field(default=None, max_length=400)
    oficio_ids: list[int] = Field(min_length=1, max_length=4)
    sector_ids: list[int] = Field(min_length=1, max_length=50)

    @field_validator("nombre_visible")
    @classmethod
    def limpiar_nombre(cls, value: str) -> str:
        cleaned = value.strip()
        if len(cleaned) < 2:
            raise ValueError("El nombre debe tener al menos 2 caracteres.")
        return cleaned

    @field_validator("oficio_ids", "sector_ids")
    @classmethod
    def sin_repetidos(cls, value: list[int]) -> list[int]:
        if any(v < 1 or v > 32767 for v in value):
            raise ValueError("Identificador fuera de rango.")
        return sorted(set(value))


def _exigir_prestador(actor: Actor) -> None:
    if actor.rol != "prestador":
        raise ApiError(403, "PROHIBIDO", "Solo una cuenta de prestador tiene este perfil.")


def _leer(conn: psycopg.Connection, actor: Actor) -> dict:
    row = conn.execute(
        """
        SELECT pf.nombre_visible, pf.telefono_e164 AS telefono, p.descripcion,
               ARRAY(SELECT oficio_id::int FROM prestador_oficios
                      WHERE prestador_id = p.perfil_id ORDER BY 1) AS oficio_ids,
               ARRAY(SELECT sector_id::int FROM coberturas
                      WHERE prestador_id = p.perfil_id ORDER BY 1) AS sector_ids
        FROM prestadores p JOIN perfiles pf ON pf.id = p.perfil_id
        WHERE p.perfil_id = %s
        """,
        (actor.id,),
    ).fetchone()
    if row is None:
        raise ApiError(404, "NO_ENCONTRADO", "Esta cuenta no tiene ficha de prestador.")
    return dict(row)


@router.get("", responses={403: {"model": ErrorResponse}, 404: {"model": ErrorResponse}})
def obtener_mi_perfil(
    actor: Annotated[Actor, Depends(get_current_actor)],
    conn: Annotated[psycopg.Connection, Depends(get_conn)],
) -> dict:
    _exigir_prestador(actor)
    return _leer(conn, actor)


@router.put(
    "",
    responses={
        403: {"model": ErrorResponse},
        404: {"model": ErrorResponse},
        409: {"model": ErrorResponse},
        422: {"model": ErrorResponse},
    },
)
def actualizar_mi_perfil(
    body: PerfilPrestadorIn,
    actor: Annotated[Actor, Depends(get_current_actor)],
    conn: Annotated[psycopg.Connection, Depends(get_conn)],
) -> dict:
    _exigir_prestador(actor)
    _leer(conn, actor)

    # Un rubro con solicitudes no se puede quitar (FK oficio_del_prestador)
    en_uso = conn.execute(
        """
        SELECT 1 FROM servicios
        WHERE prestador_id = %s AND NOT (oficio_id::int = ANY(%s))
        LIMIT 1
        """,
        (actor.id, body.oficio_ids),
    ).fetchone()
    if en_uso is not None:
        raise ApiError(409, "CONFLICTO_ESTADO", "No puedes quitar un rubro que ya tiene solicitudes.")

    descripcion = (body.descripcion or "").strip() or None
    conn.execute(
        "UPDATE perfiles SET nombre_visible = %s, telefono_e164 = %s, actualizado_en = now() WHERE id = %s",
        (body.nombre_visible, body.telefono, actor.id),
    )
    conn.execute(
        "UPDATE prestadores SET descripcion = %s WHERE perfil_id = %s",
        (descripcion, actor.id),
    )
    conn.execute(
        "DELETE FROM prestador_oficios WHERE prestador_id = %s AND NOT (oficio_id::int = ANY(%s))",
        (actor.id, body.oficio_ids),
    )
    for oficio_id in body.oficio_ids:
        conn.execute(
            "INSERT INTO prestador_oficios (prestador_id, oficio_id) VALUES (%s, %s) ON CONFLICT DO NOTHING",
            (actor.id, oficio_id),
        )
    conn.execute("DELETE FROM coberturas WHERE prestador_id = %s", (actor.id,))
    for sector_id in body.sector_ids:
        conn.execute(
            "INSERT INTO coberturas (prestador_id, sector_id) VALUES (%s, %s)",
            (actor.id, sector_id),
        )
    conn.commit()
    return _leer(conn, actor)
