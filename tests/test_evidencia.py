from __future__ import annotations

from datetime import UTC, datetime
import json
from typing import Any
from uuid import uuid4

import httpx
import pytest


def _crear_servicio_como_a(
    api_client: httpx.Client,
    auth_a: dict[str, Any],
    prestador_b_info: dict[str, Any],
    descripcion: str = "Reparación de llave de lavaplatos con filtración.",
    idempotency_key: str | None = None,
) -> httpx.Response:
    headers = dict(auth_a["headers"])
    if idempotency_key:
        headers["Idempotency-Key"] = idempotency_key
    return api_client.post(
        "/v1/servicios",
        headers=headers,
        json={
            "prestador_id": prestador_b_info["prestador_id"],
            "oficio_id": prestador_b_info["oficio_id"],
            "sector_id": prestador_b_info["sector_id"],
            "descripcion": descripcion,
        },
    )


# ---------------------------------------------------------------------------
# 7 casos obligatorios de la demo (pytest -m evidencia)
# ---------------------------------------------------------------------------


@pytest.mark.evidencia
def test_e01_cliente_crea_servicio_y_prestador_acepta(
    api_client: httpx.Client,
    auth_a: dict[str, Any],
    auth_b: dict[str, Any],
    prestador_b_info: dict[str, Any],
) -> None:
    """E01: Cliente A crea servicio (con Idempotency-Key), luego Prestador B acepta."""
    idem_key = str(uuid4())
    descripcion = f"Filtración en sifón cocina ({idem_key[:8]})"

    resp1 = _crear_servicio_como_a(
        api_client,
        auth_a,
        prestador_b_info,
        descripcion=descripcion,
        idempotency_key=idem_key,
    )
    assert resp1.status_code == 201, resp1.text
    srv = resp1.json()
    assert srv["estado_servicio"] == "solicitado"
    assert srv["estado_evidencia"] == "sin_evidencia"
    assert srv["cliente_id"] == auth_a["user_id"]
    assert srv["prestador_id"] == auth_b["user_id"]
    assert srv["aceptado_en"] is None

    creado_en = datetime.fromisoformat(srv["creado_en"].replace("Z", "+00:00"))
    assert abs((datetime.now(UTC) - creado_en).total_seconds()) < 120

    # Reintento con la misma Idempotency-Key y mismo payload → devuelve el mismo servicio sin duplicar
    resp_dup = _crear_servicio_como_a(
        api_client,
        auth_a,
        prestador_b_info,
        descripcion=descripcion,
        idempotency_key=idem_key,
    )
    assert resp_dup.status_code == 201, resp_dup.text
    assert resp_dup.json()["id"] == srv["id"]

    # Reintento con la misma Idempotency-Key pero distinto cuerpo → 409 CONFLICTO_ESTADO
    resp_conflict = _crear_servicio_como_a(
        api_client,
        auth_a,
        prestador_b_info,
        descripcion="Descripción modificada para probar conflicto",
        idempotency_key=idem_key,
    )
    assert resp_conflict.status_code == 409
    assert resp_conflict.json()["codigo"] == "CONFLICTO_ESTADO"

    # Prestador B acepta el servicio
    resp_accept = api_client.post(
        f"/v1/servicios/{srv['id']}/aceptar",
        headers=auth_b["headers"],
    )
    assert resp_accept.status_code == 200, resp_accept.text
    accepted = resp_accept.json()
    assert accepted["estado_servicio"] == "aceptado"
    assert accepted["aceptado_en"] is not None

    # Cliente A consulta el detalle y verifica el estado actualizado
    resp_get = api_client.get(
        f"/v1/servicios/{srv['id']}",
        headers=auth_a["headers"],
    )
    assert resp_get.status_code == 200, resp_get.text
    assert resp_get.json()["estado_servicio"] == "aceptado"


@pytest.mark.evidencia
def test_e02_prestador_no_puede_suplantar_cliente_id(
    api_client: httpx.Client,
    auth_a: dict[str, Any],
    auth_b: dict[str, Any],
    prestador_b_info: dict[str, Any],
) -> None:
    """E02: Prestador B intenta asociar unilateralmente un servicio a Cliente A."""
    resp = api_client.post(
        "/v1/servicios",
        headers=auth_b["headers"],
        json={
            "cliente_id": auth_a["user_id"],
            "prestador_id": prestador_b_info["prestador_id"],
            "oficio_id": prestador_b_info["oficio_id"],
            "sector_id": prestador_b_info["sector_id"],
            "descripcion": "Intento de suplantación de cliente_id",
        },
    )
    assert resp.status_code == 403, resp.text
    assert resp.json()["codigo"] == "PROHIBIDO"


@pytest.mark.evidencia
def test_e03_partes_iguales_rechazado(
    api_client: httpx.Client,
    auth_b: dict[str, Any],
    prestador_b_info: dict[str, Any],
) -> None:
    """E03: Prestador B intenta crear un servicio consigo mismo."""
    resp = api_client.post(
        "/v1/servicios",
        headers=auth_b["headers"],
        json={
            "prestador_id": auth_b["user_id"],
            "oficio_id": prestador_b_info["oficio_id"],
            "sector_id": prestador_b_info["sector_id"],
            "descripcion": "Auto-solicitud inválida",
        },
    )
    assert resp.status_code == 409, resp.text
    assert resp.json()["codigo"] == "PARTES_IGUALES"


@pytest.mark.evidencia
def test_e04_evidencia_antes_de_aceptar_rechazada(
    api_client: httpx.Client,
    auth_a: dict[str, Any],
    auth_b: dict[str, Any],
    prestador_b_info: dict[str, Any],
) -> None:
    """E04: Prestador B intenta cargar evidencia cuando el servicio aún está 'solicitado'."""
    created = _crear_servicio_como_a(api_client, auth_a, prestador_b_info)
    assert created.status_code == 201, created.text
    servicio_id = created.json()["id"]

    resp = api_client.post(
        f"/v1/servicios/{servicio_id}/evidencias",
        headers=auth_b["headers"],
    )
    assert resp.status_code == 409, resp.text
    assert resp.json()["codigo"] == "CONFLICTO_ESTADO"


@pytest.mark.evidencia
def test_e06_tercero_no_puede_revisar(
    api_client: httpx.Client,
    auth_a: dict[str, Any],
    auth_b: dict[str, Any],
    auth_c: dict[str, Any],
    prestador_b_info: dict[str, Any],
) -> None:
    """E06: Tercero C intenta confirmar o revisar un servicio de Cliente A."""
    created = _crear_servicio_como_a(api_client, auth_a, prestador_b_info)
    assert created.status_code == 201
    servicio_id = created.json()["id"]

    assert (
        api_client.post(
            f"/v1/servicios/{servicio_id}/aceptar",
            headers=auth_b["headers"],
        ).status_code
        == 200
    )

    resp = api_client.post(
        f"/v1/servicios/{servicio_id}/revisiones",
        headers=auth_c["headers"],
        json={"tipo": "confirmacion", "version": 1},
    )
    assert resp.status_code == 403, resp.text
    assert resp.json()["codigo"] == "PROHIBIDO"


@pytest.mark.evidencia
def test_e07_prestador_no_puede_revisar_adulterando_autor_id(
    api_client: httpx.Client,
    auth_a: dict[str, Any],
    auth_b: dict[str, Any],
    prestador_b_info: dict[str, Any],
) -> None:
    """E07: Prestador B intenta confirmarse a sí mismo adulterando autor_id=A en el cuerpo."""
    created = _crear_servicio_como_a(api_client, auth_a, prestador_b_info)
    assert created.status_code == 201
    servicio_id = created.json()["id"]

    assert (
        api_client.post(
            f"/v1/servicios/{servicio_id}/aceptar",
            headers=auth_b["headers"],
        ).status_code
        == 200
    )

    resp = api_client.post(
        f"/v1/servicios/{servicio_id}/revisiones",
        headers=auth_b["headers"],
        json={
            "tipo": "confirmacion",
            "version": 1,
            "autor_id": auth_a["user_id"],
        },
    )
    assert resp.status_code == 403, resp.text
    assert resp.json()["codigo"] == "PROHIBIDO"


@pytest.mark.evidencia
def test_e23_cliente_id_es_inmutable(
    api_client: httpx.Client,
    auth_a: dict[str, Any],
    auth_b: dict[str, Any],
    auth_c: dict[str, Any],
    prestador_b_info: dict[str, Any],
) -> None:
    """E23: Petición adulterada PATCH para cambiar cliente_id es rechazada y el registro no muta."""
    created = _crear_servicio_como_a(api_client, auth_a, prestador_b_info)
    assert created.status_code == 201
    servicio_id = created.json()["id"]

    for headers in (auth_a["headers"], auth_b["headers"]):
        resp = api_client.patch(
            f"/v1/servicios/{servicio_id}",
            headers=headers,
            json={"cliente_id": auth_c["user_id"]},
        )
        assert resp.status_code in (403, 405), resp.text

    detalle = api_client.get(
        f"/v1/servicios/{servicio_id}",
        headers=auth_a["headers"],
    )
    assert detalle.status_code == 200
    assert detalle.json()["cliente_id"] == auth_a["user_id"]


# ---------------------------------------------------------------------------
# Pruebas complementarias de contrato, privacidad y errores
# ---------------------------------------------------------------------------


def test_rutas_protegidas_requieren_jwt(
    api_client: httpx.Client,
    prestador_b_info: dict[str, Any],
) -> None:
    resp = api_client.post(
        "/v1/servicios",
        json={
            "prestador_id": prestador_b_info["prestador_id"],
            "oficio_id": prestador_b_info["oficio_id"],
            "sector_id": prestador_b_info["sector_id"],
            "descripcion": "Intento sin autenticación",
        },
    )
    assert resp.status_code == 401
    assert resp.json()["codigo"] == "NO_AUTENTICADO"


def test_catalogo_filtros_y_privacidad_sin_telefono(
    api_client: httpx.Client,
    prestador_b_info: dict[str, Any],
) -> None:
    oficios_resp = api_client.get("/v1/oficios")
    assert oficios_resp.status_code == 200
    assert len(oficios_resp.json()) == 4

    sectores_resp = api_client.get("/v1/sectores")
    assert sectores_resp.status_code == 200
    assert len(sectores_resp.json()) >= 12

    # Filtro por código string y sector id
    lista_resp = api_client.get(
        "/v1/prestadores",
        params={
            "oficio": prestador_b_info["oficio_codigo"],
            "sector": prestador_b_info["sector_id"],
        },
    )
    assert lista_resp.status_code == 200, lista_resp.text
    payload = lista_resp.json()
    ids = [item["id"] for item in payload["items"]]
    assert prestador_b_info["prestador_id"] in ids

    # Privacidad P02: ninguna respuesta pública expone teléfonos
    serializado = json.dumps(payload)
    assert "telefono" not in serializado.lower()
    assert "+569" not in serializado

    # Filtro con query strings vacíos (?oficio=&sector=) compatible con Retrofit/Swagger
    empty_filter_resp = api_client.get("/v1/prestadores?oficio=&sector=")
    assert empty_filter_resp.status_code == 200
    assert empty_filter_resp.json()["total"] >= 3


def test_rechazar_servicio_y_conflicto_posterior(
    api_client: httpx.Client,
    auth_a: dict[str, Any],
    auth_b: dict[str, Any],
    prestador_b_info: dict[str, Any],
) -> None:
    created = _crear_servicio_como_a(api_client, auth_a, prestador_b_info)
    assert created.status_code == 201
    servicio_id = created.json()["id"]

    rechazo = api_client.post(
        f"/v1/servicios/{servicio_id}/rechazar",
        headers=auth_b["headers"],
    )
    assert rechazo.status_code == 200, rechazo.text
    assert rechazo.json()["estado_servicio"] == "rechazado"

    reintento_aceptar = api_client.post(
        f"/v1/servicios/{servicio_id}/aceptar",
        headers=auth_b["headers"],
    )
    assert reintento_aceptar.status_code == 409
    assert reintento_aceptar.json()["codigo"] == "CONFLICTO_ESTADO"


def test_fk_compuesta_oficio_no_declarado(
    api_client: httpx.Client,
    auth_a: dict[str, Any],
    prestador_b_info: dict[str, Any],
) -> None:
    # Prestador B declara gasfiteria y cerrajeria; enviar carpinteria debe fallar por FK compuesta
    resp = api_client.post(
        "/v1/servicios",
        headers=auth_a["headers"],
        json={
            "prestador_id": prestador_b_info["prestador_id"],
            "oficio": "carpinteria",
            "sector_id": prestador_b_info["sector_id"],
            "descripcion": "Oficio que el prestador B no declaró",
        },
    )
    assert resp.status_code == 422, resp.text
    assert resp.json()["codigo"] == "VALIDACION"


def test_stub_evidencias_en_servicio_aceptado_retorna_501(
    api_client: httpx.Client,
    auth_a: dict[str, Any],
    auth_b: dict[str, Any],
    prestador_b_info: dict[str, Any],
) -> None:
    created = _crear_servicio_como_a(api_client, auth_a, prestador_b_info)
    assert created.status_code == 201
    servicio_id = created.json()["id"]

    assert (
        api_client.post(
            f"/v1/servicios/{servicio_id}/aceptar",
            headers=auth_b["headers"],
        ).status_code
        == 200
    )

    resp = api_client.post(
        f"/v1/servicios/{servicio_id}/evidencias",
        headers=auth_b["headers"],
    )
    assert resp.status_code == 501
    assert resp.json()["codigo"] == "NO_IMPLEMENTADO_TT2"


# ---------------------------------------------------------------------------
# Casos fuera del alcance de la demo (quedan declarados como skip para TT2)
# ---------------------------------------------------------------------------


@pytest.mark.skip(
    reason="Pendiente TT2: requiere Supabase Storage, Pillow/EXIF, valoraciones y moderación Ruta B"
)
@pytest.mark.parametrize(
    "caso_tt2",
    [
        "E05",
        "E08",
        "E09",
        "E10",
        "E11",
        "E12",
        "E13",
        "E14",
        "E15",
        "E16",
        "E17",
        "E18",
        "E19",
        "E20",
        "E21",
        "E22",
        "E24",
        "E25",
        "E26",
        "E27",
        "E28",
        "E29",
        "E30",
        "E31",
        "E32",
        "E33",
        "E34",
        "E35",
    ],
)
def test_casos_evidencia_fuera_de_demo_tt2(caso_tt2: str) -> None:
    raise AssertionError(f"{caso_tt2} pertenece al alcance de TT2")
