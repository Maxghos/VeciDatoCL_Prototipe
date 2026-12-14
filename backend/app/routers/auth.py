from __future__ import annotations

from typing import Annotated

from fastapi import APIRouter, Depends
import psycopg

from app.auth import authenticate_password
from app.config import Settings, get_settings
from app.db import get_conn
from app.errors import ErrorResponse
from app.schemas import LoginRequest, LoginResponse

router = APIRouter(prefix="/v1/auth", tags=["Autenticación"])


@router.post(
    "/login",
    response_model=LoginResponse,
    responses={401: {"model": ErrorResponse}, 403: {"model": ErrorResponse}},
    summary="Autenticar cuenta y obtener JWT Bearer",
)
def login(
    body: LoginRequest,
    conn: Annotated[psycopg.Connection, Depends(get_conn)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> LoginResponse:
    result = authenticate_password(body.email, body.password, conn, settings)
    return LoginResponse(**result)
