from __future__ import annotations

import os
from typing import Any

import httpx
import pytest


def _base_url() -> str:
    return os.getenv("API_BASE_URL", "http://localhost:8000").rstrip("/")


def _login(client: httpx.Client, email: str, password: str) -> dict[str, Any]:
    resp = client.post(
        "/v1/auth/login",
        json={"email": email, "password": password},
    )
    assert resp.status_code == 200, f"Login falló para {email}: {resp.status_code} {resp.text}"
    data = resp.json()
    return {
        "access_token": data["access_token"],
        "user_id": data["user_id"],
        "rol": data["rol"],
        "nombre_visible": data["nombre_visible"],
        "headers": {"Authorization": f"Bearer {data['access_token']}"},
    }


@pytest.fixture(scope="session")
def api_client() -> httpx.Client:
    with httpx.Client(base_url=_base_url(), timeout=15.0) as client:
        health = client.get("/health")
        assert health.status_code == 200, f"/health no respondió OK: {health.text}"
        yield client


@pytest.fixture(scope="session")
def demo_password() -> str:
    return os.getenv("DEMO_USER_PASSWORD", "DemoVeciDato2026!")


@pytest.fixture(scope="session")
def auth_a(api_client: httpx.Client, demo_password: str) -> dict[str, Any]:
    email = os.getenv("DEMO_CLIENTE_A_EMAIL", "cliente.a@demo.vecidato.cl")
    return _login(api_client, email, demo_password)


@pytest.fixture(scope="session")
def auth_b(api_client: httpx.Client, demo_password: str) -> dict[str, Any]:
    email = os.getenv("DEMO_PRESTADOR_B_EMAIL", "prestador.b@demo.vecidato.cl")
    return _login(api_client, email, demo_password)


@pytest.fixture(scope="session")
def auth_c(api_client: httpx.Client, demo_password: str) -> dict[str, Any]:
    email = os.getenv("DEMO_TERCERO_C_EMAIL", "tercero.c@demo.vecidato.cl")
    return _login(api_client, email, demo_password)


@pytest.fixture(scope="session")
def prestador_b_info(
    api_client: httpx.Client, auth_b: dict[str, Any]
) -> dict[str, Any]:
    resp = api_client.get(f"/v1/prestadores/{auth_b['user_id']}")
    assert resp.status_code == 200, f"No se encontró perfil de Prestador B: {resp.text}"
    data = resp.json()
    assert data["oficios"], "Prestador B debe tener al menos un oficio declarado"
    assert data["sectores"], "Prestador B debe tener al menos un sector de cobertura"
    return {
        "prestador_id": data["id"],
        "oficio_id": data["oficios"][0]["id"],
        "oficio_codigo": data["oficios"][0]["codigo"],
        "sector_id": data["sectores"][0]["id"],
    }
