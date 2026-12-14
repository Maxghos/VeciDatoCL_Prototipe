from __future__ import annotations

from datetime import datetime
import re
from typing import Any, Literal
from uuid import UUID

from pydantic import BaseModel, ConfigDict, Field, field_validator

_EMAIL_RE = re.compile(r"^[^@\s]+@[^@\s]+\.[^@\s]+$")


class LoginRequest(BaseModel):
    email: str = Field(min_length=3, max_length=254)
    password: str = Field(min_length=1, max_length=200)

    @field_validator("email")
    @classmethod
    def validate_email_format(cls, value: str) -> str:
        cleaned = value.strip()
        if not _EMAIL_RE.match(cleaned):
            raise ValueError("El correo electrónico no tiene un formato válido.")
        return cleaned


class LoginResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    user_id: UUID
    rol: str
    nombre_visible: str


class OficioOut(BaseModel):
    id: int
    codigo: str
    nombre: str


class SectorOut(BaseModel):
    id: int
    nombre: str
    comuna: str


class SectorRefOut(BaseModel):
    id: int
    nombre: str


class PrestadorItemOut(BaseModel):
    id: UUID
    nombre_visible: str
    descripcion: str | None = None
    oficios: list[OficioOut]
    sectores: list[SectorRefOut]
    promedio: float | None = None
    n_valoraciones: int = 0
    trabajos_registrados: int = 0
    trabajos_confirmados: int = 0


class PrestadoresPageOut(BaseModel):
    items: list[PrestadorItemOut]
    page: int
    size: int
    total: int


class CrearServicioRequest(BaseModel):
    # Permitimos campos extra para detectar y rechazar explícitamente suplantación de cliente_id (E02)
    model_config = ConfigDict(extra="allow")

    prestador_id: UUID
    oficio_id: int | None = Field(default=None, ge=1, le=32767)
    oficio: str | None = Field(default=None, max_length=40)
    sector_id: int = Field(ge=1, le=32767)
    descripcion: str = Field(min_length=3, max_length=500)


class ServicioOut(BaseModel):
    id: UUID
    cliente_id: UUID
    prestador_id: UUID
    prestador_nombre: str
    oficio_id: int
    oficio_codigo: str
    oficio_nombre: str
    sector_id: int
    sector_nombre: str
    descripcion: str
    estado_servicio: str
    estado_evidencia: str
    version_vigente: int | None = None
    publicado: bool
    creado_en: datetime
    aceptado_en: datetime | None = None


class ServicioDetalleOut(ServicioOut):
    versiones: list[dict[str, Any]] = Field(default_factory=list)
    revisiones: list[dict[str, Any]] = Field(default_factory=list)
    replicas: list[dict[str, Any]] = Field(default_factory=list)
    valoracion: dict[str, Any] | None = None


class CrearRevisionRequest(BaseModel):
    # Ignoramos cualquier autor_id enviado en el cuerpo; el actor siempre proviene del JWT (E07)
    model_config = ConfigDict(extra="ignore")

    tipo: Literal["confirmacion", "observacion"]
    version: int = Field(ge=1, le=32767)
    texto: str | None = Field(default=None, max_length=1000)


class RevisionOut(BaseModel):
    id: UUID
    servicio_id: UUID
    version: int
    tipo: str
    estado_evidencia: str
