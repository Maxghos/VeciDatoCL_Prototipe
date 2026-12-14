from __future__ import annotations

from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, Query
import psycopg

from app.db import get_conn
from app.errors import ApiError, ErrorResponse
from app.schemas import (
    OficioOut,
    PrestadorItemOut,
    PrestadoresPageOut,
    SectorOut,
    SectorRefOut,
)

router = APIRouter(prefix="/v1", tags=["Catálogo público"])


def _load_catalog_maps(
    conn: psycopg.Connection,
) -> tuple[dict[str, OficioOut], dict[int, OficioOut], dict[int, SectorRefOut]]:
    oficios_rows = conn.execute(
        "SELECT id, codigo, nombre FROM oficios ORDER BY id"
    ).fetchall()
    oficios_by_code: dict[str, OficioOut] = {}
    oficios_by_id: dict[int, OficioOut] = {}
    for row in oficios_rows:
        item = OficioOut(id=row["id"], codigo=row["codigo"], nombre=row["nombre"])
        oficios_by_code[item.codigo] = item
        oficios_by_id[item.id] = item

    sectores_rows = conn.execute("SELECT id, nombre FROM sectores ORDER BY id").fetchall()
    sectores_by_id = {
        row["id"]: SectorRefOut(id=row["id"], nombre=row["nombre"]) for row in sectores_rows
    }
    return oficios_by_code, oficios_by_id, sectores_by_id


def _build_prestador_item(
    row: dict,
    oficios_by_code: dict[str, OficioOut],
    sectores_by_id: dict[int, SectorRefOut],
) -> PrestadorItemOut:
    raw_oficios = row.get("oficios") or []
    raw_sectores = row.get("sectores") or []
    oficios = sorted(
        (oficios_by_code[c] for c in raw_oficios if c in oficios_by_code),
        key=lambda x: x.id,
    )
    sectores = sorted(
        (sectores_by_id[s] for s in raw_sectores if s in sectores_by_id),
        key=lambda x: x.id,
    )
    promedio = row.get("promedio")
    return PrestadorItemOut(
        id=row["perfil_id"],
        nombre_visible=row["nombre_visible"],
        descripcion=row.get("descripcion"),
        oficios=oficios,
        sectores=sectores,
        promedio=float(promedio) if promedio is not None else None,
        n_valoraciones=int(row.get("n_valoraciones") or 0),
        trabajos_registrados=int(row.get("trabajos_registrados") or 0),
        trabajos_confirmados=int(row.get("trabajos_confirmados") or 0),
    )


@router.get(
    "/oficios",
    response_model=list[OficioOut],
    summary="Listar el catálogo cerrado de 4 oficios",
)
def listar_oficios(
    conn: Annotated[psycopg.Connection, Depends(get_conn)],
) -> list[OficioOut]:
    rows = conn.execute("SELECT id, codigo, nombre FROM oficios ORDER BY id").fetchall()
    return [OficioOut(**row) for row in rows]


@router.get(
    "/sectores",
    response_model=list[SectorOut],
    summary="Listar sectores de Puente Alto",
)
def listar_sectores(
    conn: Annotated[psycopg.Connection, Depends(get_conn)],
) -> list[SectorOut]:
    rows = conn.execute(
        "SELECT id, nombre, comuna FROM sectores ORDER BY id"
    ).fetchall()
    return [SectorOut(**row) for row in rows]


@router.get(
    "/prestadores",
    response_model=PrestadoresPageOut,
    responses={422: {"model": ErrorResponse}},
    summary="Buscar prestadores publicados con filtro opcional por oficio y sector",
)
def listar_prestadores(
    conn: Annotated[psycopg.Connection, Depends(get_conn)],
    oficio: str | None = Query(
        default=None,
        description="Código del oficio (carpinteria, gasfiteria, pintura, cerrajeria) o ID numérico",
    ),
    sector: str | None = Query(
        default=None,
        description="ID numérico del sector en Puente Alto",
    ),
    page: int = Query(default=1, ge=1),
    size: int = Query(default=20, ge=1, le=50),
) -> PrestadoresPageOut:
    oficios_by_code, oficios_by_id, sectores_by_id = _load_catalog_maps(conn)

    conditions: list[str] = []
    params: list[object] = []

    if oficio is not None and oficio.strip():
        oficio_clean = oficio.strip()
        if oficio_clean.isascii() and oficio_clean.isdigit():
            try:
                oficio_num = int(oficio_clean)
            except ValueError:
                return PrestadoresPageOut(items=[], page=page, size=size, total=0)
            if not (1 <= oficio_num <= 32767):
                return PrestadoresPageOut(items=[], page=page, size=size, total=0)
            found = oficios_by_id.get(oficio_num)
            if found is None:
                return PrestadoresPageOut(items=[], page=page, size=size, total=0)
            oficio_codigo = found.codigo
        else:
            oficio_codigo = oficio_clean.lower()
        conditions.append("%s = ANY(vp.oficios)")
        params.append(oficio_codigo)

    if sector is not None and sector.strip():
        sector_clean = sector.strip()
        if not (sector_clean.isascii() and sector_clean.isdigit()):
            raise ApiError(
                422,
                "VALIDACION",
                "El parámetro sector debe ser un entero positivo.",
            )
        try:
            sector_val = int(sector_clean)
        except ValueError as exc:
            raise ApiError(
                422,
                "VALIDACION",
                "El parámetro sector debe ser un entero positivo.",
            ) from exc
        if not (1 <= sector_val <= 32767):
            raise ApiError(
                422,
                "VALIDACION",
                "El parámetro sector debe ser un entero entre 1 y 32767.",
            )
        conditions.append("%s = ANY(vp.sectores)")
        params.append(sector_val)

    where_sql = f"WHERE {' AND '.join(conditions)}" if conditions else ""

    total_row = conn.execute(
        f"SELECT count(*) AS total FROM v_prestadores_publicos vp {where_sql}",
        params,
    ).fetchone()
    total = int(total_row["total"]) if total_row else 0

    offset = (page - 1) * size
    rows = conn.execute(
        f"""
        SELECT
          vp.perfil_id,
          vp.nombre_visible,
          vp.descripcion,
          vp.oficios,
          vp.sectores,
          vr.promedio,
          coalesce(vr.n_valoraciones, 0) AS n_valoraciones,
          coalesce(vr.trabajos_registrados, 0) AS trabajos_registrados,
          coalesce(vr.trabajos_confirmados, 0) AS trabajos_confirmados
        FROM v_prestadores_publicos vp
        LEFT JOIN v_resumen_prestador vr ON vr.perfil_id = vp.perfil_id
        {where_sql}
        ORDER BY vp.nombre_visible ASC, vp.perfil_id ASC
        LIMIT %s OFFSET %s
        """,
        [*params, size, offset],
    ).fetchall()

    items = [
        _build_prestador_item(row, oficios_by_code, sectores_by_id) for row in rows
    ]
    return PrestadoresPageOut(items=items, page=page, size=size, total=total)


@router.get(
    "/prestadores/{prestador_id}",
    response_model=PrestadorItemOut,
    responses={404: {"model": ErrorResponse}},
    summary="Obtener perfil público de un prestador (sin exponer teléfono)",
)
def obtener_prestador(
    prestador_id: UUID,
    conn: Annotated[psycopg.Connection, Depends(get_conn)],
) -> PrestadorItemOut:
    row = conn.execute(
        """
        SELECT
          vp.perfil_id,
          vp.nombre_visible,
          vp.descripcion,
          vp.oficios,
          vp.sectores,
          vr.promedio,
          coalesce(vr.n_valoraciones, 0) AS n_valoraciones,
          coalesce(vr.trabajos_registrados, 0) AS trabajos_registrados,
          coalesce(vr.trabajos_confirmados, 0) AS trabajos_confirmados
        FROM v_prestadores_publicos vp
        LEFT JOIN v_resumen_prestador vr ON vr.perfil_id = vp.perfil_id
        WHERE vp.perfil_id = %s
        """,
        (prestador_id,),
    ).fetchone()
    if row is None:
        raise ApiError(404, "NO_ENCONTRADO", "Prestador no encontrado o no publicado.")

    oficios_by_code, _, sectores_by_id = _load_catalog_maps(conn)
    return _build_prestador_item(row, oficios_by_code, sectores_by_id)
