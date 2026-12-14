from __future__ import annotations

from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, Header, Query, status
from fastapi.responses import JSONResponse
import psycopg

from app.auth import Actor, get_current_actor
from app.config import Settings, get_settings
from app.db import get_conn
from app.errors import ApiError, ErrorResponse
from app.idempotency import IdempotencyStore, get_idempotency_store
from app.schemas import (
    CrearRevisionRequest,
    CrearServicioRequest,
    RevisionOut,
    ServicioDetalleOut,
    ServicioOut,
)

router = APIRouter(prefix="/v1/servicios", tags=["Servicios y evidencia"])


_SELECT_SERVICIO = """
        SELECT
          s.id,
          s.cliente_id,
          s.prestador_id,
          pf_p.nombre_visible AS prestador_nombre,
          s.oficio_id,
          o.codigo AS oficio_codigo,
          o.nombre AS oficio_nombre,
          s.sector_id,
          sec.nombre AS sector_nombre,
          s.descripcion,
          s.estado_servicio::text AS estado_servicio,
          s.estado_evidencia::text AS estado_evidencia,
          s.version_vigente,
          s.publicado,
          s.creado_en,
          s.aceptado_en
        FROM servicios s
        JOIN perfiles pf_p ON pf_p.id = s.prestador_id
        JOIN oficios o ON o.id = s.oficio_id
        JOIN sectores sec ON sec.id = s.sector_id
"""


def _fetch_servicio(conn: psycopg.Connection, servicio_id: UUID) -> dict | None:
    return conn.execute(_SELECT_SERVICIO + " WHERE s.id = %s", (servicio_id,)).fetchone()


@router.get(
    "",
    response_model=list[ServicioOut],
    responses={401: {"model": ErrorResponse}},
    summary="Solicitudes recibidas por el prestador autenticado (paginado)",
)
def listar_recibidas(
    actor: Annotated[Actor, Depends(get_current_actor)],
    conn: Annotated[psycopg.Connection, Depends(get_conn)],
    page: Annotated[int, Query(ge=1, le=1000)] = 1,
    size: Annotated[int, Query(ge=1, le=50)] = 20,
) -> list[ServicioOut]:
    rows = conn.execute(
        _SELECT_SERVICIO + " WHERE s.prestador_id = %s ORDER BY s.creado_en DESC, s.id LIMIT %s OFFSET %s",
        (actor.id, size, (page - 1) * size),
    ).fetchall()
    return [ServicioOut(**row) for row in rows]


@router.post(
    "",
    response_model=ServicioOut,
    status_code=status.HTTP_201_CREATED,
    responses={
        401: {"model": ErrorResponse},
        403: {"model": ErrorResponse},
        404: {"model": ErrorResponse},
        409: {"model": ErrorResponse},
        422: {"model": ErrorResponse},
    },
    summary="Crear una solicitud de servicio (cliente derivado siempre del JWT)",
)
def crear_servicio(
    body: CrearServicioRequest,
    actor: Annotated[Actor, Depends(get_current_actor)],
    conn: Annotated[psycopg.Connection, Depends(get_conn)],
    settings: Annotated[Settings, Depends(get_settings)],
    idempotency_key: Annotated[str | None, Header(alias="Idempotency-Key")] = None,
) -> ServicioOut | JSONResponse:
    if actor.rol == "admin":
        raise ApiError(
            403,
            "PROHIBIDO",
            "Una cuenta administradora no puede crear solicitudes de servicio.",
        )

    # E02: Rechazo explícito si intentan asociar un cliente_id ajeno en el cuerpo
    extra = body.model_extra or {}
    if "cliente_id" in extra and extra["cliente_id"] is not None:
        if str(extra["cliente_id"]).strip().lower() != str(actor.id).lower():
            raise ApiError(
                403,
                "PROHIBIDO",
                "No está permitido suplantar cliente_id; el cliente se toma del token.",
            )

    descripcion_clean = body.descripcion.strip()
    if len(descripcion_clean) < 3 or len(descripcion_clean) > 500:
        raise ApiError(
            422,
            "VALIDACION",
            "La descripción debe tener entre 3 y 500 caracteres.",
        )

    # Resolver oficio_id principal o alias oficio (código string de Tabla 14)
    resolved_oficio_id: int | None = body.oficio_id
    if body.oficio is not None and body.oficio.strip():
        oficio_row = conn.execute(
            "SELECT id FROM oficios WHERE codigo = %s",
            (body.oficio.strip().lower(),),
        ).fetchone()
        if oficio_row is None:
            raise ApiError(
                422,
                "VALIDACION",
                f"El oficio '{body.oficio}' no existe en el catálogo.",
            )
        if resolved_oficio_id is not None and resolved_oficio_id != oficio_row["id"]:
            raise ApiError(
                422,
                "VALIDACION",
                "Los campos oficio_id y oficio no corresponden al mismo oficio.",
            )
        resolved_oficio_id = int(oficio_row["id"])

    if resolved_oficio_id is None:
        raise ApiError(
            422,
            "VALIDACION",
            "Debes enviar oficio_id (entero) u oficio (código).",
        )

    store: IdempotencyStore = get_idempotency_store(settings.idempotency_ttl_seconds)
    payload_hash = ""
    key_clean = idempotency_key.strip() if idempotency_key else ""
    reserved_idem = False
    if key_clean:
        if len(key_clean) > 128:
            raise ApiError(
                422,
                "VALIDACION",
                "La cabecera Idempotency-Key no puede superar los 128 caracteres.",
            )
        payload_hash = store.compute_payload_hash(
            {
                "prestador_id": str(body.prestador_id),
                "oficio_id": resolved_oficio_id,
                "sector_id": body.sector_id,
                "descripcion": descripcion_clean,
            }
        )
        cached = store.begin(actor.id, "POST", "/v1/servicios", key_clean, payload_hash)
        if cached is not None:
            cached_status, cached_body = cached
            return JSONResponse(status_code=cached_status, content=cached_body)
        reserved_idem = True

    try:
        created = conn.execute(
            "SELECT crear_servicio(%s, %s, %s::smallint, %s::smallint, %s) AS id",
            (actor.id, body.prestador_id, resolved_oficio_id, body.sector_id, descripcion_clean),
        ).fetchone()
        conn.commit()
        assert created is not None

        row = _fetch_servicio(conn, created["id"])
        assert row is not None
        servicio_out = ServicioOut(**row)

        if reserved_idem:
            store.complete(
                actor.id,
                "POST",
                "/v1/servicios",
                key_clean,
                payload_hash,
                status.HTTP_201_CREATED,
                servicio_out.model_dump(mode="json"),
            )
    except BaseException:
        if reserved_idem:
            store.abort(actor.id, "POST", "/v1/servicios", key_clean)
        raise

    return servicio_out


@router.get(
    "/{servicio_id}",
    response_model=ServicioDetalleOut,
    responses={
        401: {"model": ErrorResponse},
        403: {"model": ErrorResponse},
        404: {"model": ErrorResponse},
    },
    summary="Consultar detalle privado de un servicio (solo partes asociadas o admin)",
)
def obtener_servicio(
    servicio_id: UUID,
    actor: Annotated[Actor, Depends(get_current_actor)],
    conn: Annotated[psycopg.Connection, Depends(get_conn)],
) -> ServicioDetalleOut:
    row = _fetch_servicio(conn, servicio_id)
    if row is None:
        raise ApiError(404, "NO_ENCONTRADO", "Servicio no encontrado.")

    is_party = actor.id in (row["cliente_id"], row["prestador_id"])
    if not is_party and actor.rol != "admin":
        raise ApiError(
            403,
            "PROHIBIDO",
            "No tienes autorización para ver el detalle privado de este servicio.",
        )

    if not is_party and actor.rol == "admin":
        conn.execute(
            "SELECT registrar_evento(%s, %s, 'consulta_privada_admin', 'servicio', %s, NULL)",
            (servicio_id, actor.id, str(servicio_id)),
        )
        conn.commit()

    versiones = conn.execute(
        """
        SELECT id, numero, creada_por, creada_en, manifiesto_sha256
        FROM versiones_evidencia
        WHERE servicio_id = %s
        ORDER BY numero ASC
        """,
        (servicio_id,),
    ).fetchall()

    revisiones = conn.execute(
        """
        SELECT id, version_id, autor_id, tipo::text AS tipo, texto, creada_en
        FROM revisiones
        WHERE servicio_id = %s
        ORDER BY creada_en ASC
        """,
        (servicio_id,),
    ).fetchall()

    replicas = conn.execute(
        """
        SELECT rep.id, rep.revision_id, rep.autor_id, rep.texto, rep.creada_en
        FROM replicas rep
        JOIN revisiones rev ON rev.id = rep.revision_id
        WHERE rev.servicio_id = %s
        ORDER BY rep.creada_en ASC
        """,
        (servicio_id,),
    ).fetchall()

    valoracion = conn.execute(
        """
        SELECT id, version_id, estrellas, comentario, publicado, creada_en
        FROM valoraciones
        WHERE servicio_id = %s
        """,
        (servicio_id,),
    ).fetchone()

    return ServicioDetalleOut(
        **row,
        versiones=list(versiones),
        revisiones=list(revisiones),
        replicas=list(replicas),
        valoracion=dict(valoracion) if valoracion is not None else None,
    )


@router.post(
    "/{servicio_id}/aceptar",
    response_model=ServicioOut,
    responses={
        401: {"model": ErrorResponse},
        403: {"model": ErrorResponse},
        404: {"model": ErrorResponse},
        409: {"model": ErrorResponse},
    },
    summary="Aceptar solicitud de servicio (solo prestador asociado)",
)
def aceptar_servicio(
    servicio_id: UUID,
    actor: Annotated[Actor, Depends(get_current_actor)],
    conn: Annotated[psycopg.Connection, Depends(get_conn)],
) -> ServicioOut:
    conn.execute("SELECT aceptar_servicio(%s, %s)", (servicio_id, actor.id))
    conn.commit()
    row = _fetch_servicio(conn, servicio_id)
    assert row is not None
    return ServicioOut(**row)


@router.post(
    "/{servicio_id}/rechazar",
    response_model=ServicioOut,
    responses={
        401: {"model": ErrorResponse},
        403: {"model": ErrorResponse},
        404: {"model": ErrorResponse},
        409: {"model": ErrorResponse},
    },
    summary="Rechazar solicitud de servicio (solo prestador asociado)",
)
def rechazar_servicio(
    servicio_id: UUID,
    actor: Annotated[Actor, Depends(get_current_actor)],
    conn: Annotated[psycopg.Connection, Depends(get_conn)],
) -> ServicioOut:
    conn.execute(
        "SELECT cerrar_solicitud(%s, %s, 'rechazado'::estado_servicio)",
        (servicio_id, actor.id),
    )
    conn.commit()
    row = _fetch_servicio(conn, servicio_id)
    assert row is not None
    return ServicioOut(**row)


@router.post(
    "/{servicio_id}/evidencias",
    status_code=status.HTTP_501_NOT_IMPLEMENTED,
    responses={
        401: {"model": ErrorResponse},
        403: {"model": ErrorResponse},
        404: {"model": ErrorResponse},
        409: {"model": ErrorResponse},
        501: {"model": ErrorResponse},
    },
    summary="Stub demo TT1: valida 409 CONFLICTO_ESTADO (E04) sin Storage",
)
def stub_cargar_evidencias(
    servicio_id: UUID,
    actor: Annotated[Actor, Depends(get_current_actor)],
    conn: Annotated[psycopg.Connection, Depends(get_conn)],
) -> JSONResponse:
    row = conn.execute(
        """
        SELECT id, prestador_id, estado_servicio::text AS estado_servicio
        FROM servicios
        WHERE id = %s
        """,
        (servicio_id,),
    ).fetchone()
    if row is None:
        raise ApiError(404, "NO_ENCONTRADO", "Servicio no encontrado.")
    if row["prestador_id"] != actor.id:
        raise ApiError(
            403,
            "PROHIBIDO",
            "Solo el prestador asociado puede cargar evidencia en este servicio.",
        )
    if row["estado_servicio"] != "aceptado":
        if row["estado_servicio"] in ("rechazado", "cancelado"):
            mensaje = (
                f"No se puede incorporar evidencia porque el servicio está en estado "
                f"'{row['estado_servicio']}'."
            )
        else:
            mensaje = "No se puede incorporar evidencia antes de aceptar el servicio."
        raise ApiError(
            409,
            "CONFLICTO_ESTADO",
            mensaje,
        )
    raise ApiError(
        501,
        "NO_IMPLEMENTADO_TT2",
        "La carga fotográfica hacia Supabase Storage se implementa en TT2.",
    )


@router.post(
    "/{servicio_id}/revisiones",
    response_model=RevisionOut,
    status_code=status.HTTP_201_CREATED,
    responses={
        401: {"model": ErrorResponse},
        403: {"model": ErrorResponse},
        404: {"model": ErrorResponse},
        409: {"model": ErrorResponse},
        422: {"model": ErrorResponse},
    },
    summary="Registrar revisión (invoca revisar() de schema.sql; valida 403 en E06/E07)",
)
def crear_revision(
    servicio_id: UUID,
    body: CrearRevisionRequest,
    actor: Annotated[Actor, Depends(get_current_actor)],
    conn: Annotated[psycopg.Connection, Depends(get_conn)],
) -> RevisionOut:
    created = conn.execute(
        "SELECT revisar(%s, %s, %s::smallint, %s::tipo_revision, %s) AS id",
        (servicio_id, actor.id, body.version, body.tipo, body.texto),
    ).fetchone()
    conn.commit()
    assert created is not None

    srv = conn.execute(
        "SELECT estado_evidencia::text AS estado_evidencia FROM servicios WHERE id = %s",
        (servicio_id,),
    ).fetchone()
    assert srv is not None
    return RevisionOut(
        id=created["id"],
        servicio_id=servicio_id,
        version=body.version,
        tipo=body.tipo,
        estado_evidencia=srv["estado_evidencia"],
    )
