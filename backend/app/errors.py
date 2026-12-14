from __future__ import annotations

from typing import Any

from fastapi import FastAPI, Request
from fastapi.encoders import jsonable_encoder
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
import psycopg
from pydantic import BaseModel
from starlette.exceptions import HTTPException as StarletteHTTPException


class ErrorResponse(BaseModel):
    codigo: str
    mensaje: str
    detalle: Any | None = None


class ApiError(Exception):
    def __init__(
        self,
        status_code: int,
        codigo: str,
        mensaje: str,
        detalle: Any | None = None,
    ) -> None:
        super().__init__(mensaje)
        self.status_code = status_code
        self.codigo = codigo
        self.mensaje = mensaje
        self.detalle = detalle


def translate_db_error(exc: psycopg.Error) -> ApiError:
    sqlstate = getattr(exc, "sqlstate", None) or ""
    diag = getattr(exc, "diag", None)
    constraint = (getattr(diag, "constraint_name", None) or "").lower()
    msg = str(exc) or ""
    msg_upper = msg.upper()

    if sqlstate == "42501":
        return ApiError(403, "PROHIBIDO", "No tienes permisos para ejecutar esta operación.")

    if sqlstate == "P0002":
        return ApiError(404, "NO_ENCONTRADO", "El recurso solicitado no existe o no es visible.")

    if sqlstate == "55000":
        if "VERSION_NO_VIGENTE" in msg_upper:
            return ApiError(
                409,
                "VERSION_NO_VIGENTE",
                "La versión de evidencia indicada ya fue reemplazada y no es vigente.",
            )
        return ApiError(
            409,
            "CONFLICTO_ESTADO",
            "Transición u operación no permitida en el estado actual del recurso.",
        )

    if sqlstate == "23514":
        if "PARTES_IGUALES" in msg_upper or constraint == "partes_distintas":
            return ApiError(
                409,
                "PARTES_IGUALES",
                "El cliente y el prestador deben ser cuentas distintas.",
            )
        if "PARTES_INMUTABLES" in msg_upper:
            return ApiError(
                403,
                "PROHIBIDO",
                "Las partes del servicio no pueden modificarse después de su creación.",
            )
        if constraint == "archivos_bytes_check":
            return ApiError(
                413,
                "ARCHIVO_GRANDE",
                "La imagen procesada supera el límite máximo permitido de 2 MB.",
            )
        return ApiError(
            422,
            "VALIDACION",
            "Los datos incumplen una restricción de dominio.",
            detalle={"constraint": constraint or None},
        )

    if sqlstate == "23505":
        return ApiError(
            409,
            "DUPLICADO",
            "Ya existe un registro duplicado para esta operación.",
            detalle={"constraint": constraint or None},
        )

    if sqlstate in ("22003", "22023", "22P02", "23503"):
        if constraint == "oficio_del_prestador":
            return ApiError(
                422,
                "VALIDACION",
                "El prestador seleccionado no declara el oficio solicitado.",
                detalle={"constraint": constraint},
            )
        return ApiError(
            422,
            "VALIDACION",
            "Parámetros o referencias inválidas.",
            detalle={"constraint": constraint or None},
        )

    return ApiError(500, "ERROR_INTERNO", "Error interno al procesar la operación en base de datos.")


def _error_payload(codigo: str, mensaje: str, detalle: Any | None = None) -> dict[str, Any]:
    return {"codigo": codigo, "mensaje": mensaje, "detalle": detalle}


def register_exception_handlers(app: FastAPI) -> None:
    @app.exception_handler(ApiError)
    async def handle_api_error(_request: Request, exc: ApiError) -> JSONResponse:
        return JSONResponse(
            status_code=exc.status_code,
            content=_error_payload(exc.codigo, exc.mensaje, exc.detalle),
        )

    @app.exception_handler(psycopg.Error)
    async def handle_db_error(_request: Request, exc: psycopg.Error) -> JSONResponse:
        api_err = translate_db_error(exc)
        return JSONResponse(
            status_code=api_err.status_code,
            content=_error_payload(api_err.codigo, api_err.mensaje, api_err.detalle),
        )

    @app.exception_handler(RequestValidationError)
    async def handle_validation_error(
        _request: Request, exc: RequestValidationError
    ) -> JSONResponse:
        raw_errors = exc.errors()
        sanitized_errors = []
        has_json_invalid = False
        for err in raw_errors:
            if err.get("type") == "json_invalid":
                has_json_invalid = True
            clean = jsonable_encoder({k: v for k, v in err.items() if k != "ctx"})
            sanitized_errors.append(clean)
        if has_json_invalid:
            return JSONResponse(
                status_code=400,
                content=_error_payload(
                    "SOLICITUD_INVALIDA",
                    "El cuerpo de la solicitud contiene JSON mal formado.",
                    sanitized_errors,
                ),
            )
        return JSONResponse(
            status_code=422,
            content=_error_payload(
                "VALIDACION",
                "Error de validación en los datos de entrada.",
                sanitized_errors,
            ),
        )

    @app.exception_handler(StarletteHTTPException)
    async def handle_http_exception(
        _request: Request, exc: StarletteHTTPException
    ) -> JSONResponse:
        status_map = {
            400: "SOLICITUD_INVALIDA",
            401: "NO_AUTENTICADO",
            403: "PROHIBIDO",
            404: "NO_ENCONTRADO",
            405: "METODO_NO_PERMITIDO",
            409: "CONFLICTO_ESTADO",
            422: "VALIDACION",
            429: "LIMITE",
        }
        codigo = status_map.get(exc.status_code, "ERROR_HTTP")
        return JSONResponse(
            status_code=exc.status_code,
            content=_error_payload(codigo, str(exc.detail)),
        )

    @app.exception_handler(Exception)
    async def handle_unexpected_error(_request: Request, _exc: Exception) -> JSONResponse:
        return JSONResponse(
            status_code=500,
            content=_error_payload(
                "ERROR_INTERNO",
                "Error interno inesperado del servidor.",
            ),
        )
