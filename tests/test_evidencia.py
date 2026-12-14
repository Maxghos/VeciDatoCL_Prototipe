from __future__ import annotations

import base64
from datetime import UTC, datetime
import json
import threading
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


def _forged_jwt(header: dict[str, Any], payload: dict[str, Any], sig: str = "ZmFrZQ") -> str:
    def _b64(obj: dict[str, Any]) -> str:
        raw = json.dumps(obj, separators=(",", ":")).encode("utf-8")
        return base64.urlsafe_b64encode(raw).decode("ascii").rstrip("=")

    return f"{_b64(header)}.{_b64(payload)}.{sig}"


def test_jwt_forjados_retornan_401_json(api_client: httpx.Client) -> None:
    dummy_payload = {"sub": str(uuid4()), "exp": 9999999999}
    forged_tokens = [
        _forged_jwt({"alg": "none", "typ": "JWT"}, dummy_payload, sig=""),
        _forged_jwt({"alg": "RS256", "typ": "JWT"}, dummy_payload),
        _forged_jwt({"alg": "ES256", "typ": "JWT", "kid": "unknown-kid-audit"}, dummy_payload),
        _forged_jwt({}, dummy_payload),
        _forged_jwt({"alg": "HS384", "typ": "JWT"}, dummy_payload),
    ]
    target = f"/v1/servicios/{uuid4()}"
    for token in forged_tokens:
        resp = api_client.get(target, headers={"Authorization": f"Bearer {token}"})
        assert resp.status_code == 401, resp.text
        assert resp.headers.get("content-type", "").startswith("application/json")
        assert resp.json()["codigo"] == "NO_AUTENTICADO"


def test_cors_wildcard_no_permite_credentials(api_client: httpx.Client) -> None:
    origin = "https://evil.example.com"
    preflight = api_client.options(
        "/v1/servicios",
        headers={
            "Origin": origin,
            "Access-Control-Request-Method": "POST",
        },
    )
    assert preflight.status_code in (200, 204), preflight.text
    assert preflight.headers.get("access-control-allow-credentials", "").lower() != "true"

    get_resp = api_client.get("/v1/oficios", headers={"Origin": origin})
    assert get_resp.status_code == 200, get_resp.text
    assert get_resp.headers.get("access-control-allow-credentials", "").lower() != "true"


def test_catalogo_unicode_y_orden_bruno(
    api_client: httpx.Client,
    prestador_b_info: dict[str, Any],
) -> None:
    resp_sector = api_client.get("/v1/prestadores?sector=%C2%B2")
    assert resp_sector.status_code == 422, resp_sector.text
    assert resp_sector.json()["codigo"] == "VALIDACION"

    resp_oficio = api_client.get("/v1/prestadores?oficio=%C2%B2")
    assert resp_oficio.status_code == 200, resp_oficio.text
    assert resp_oficio.json()["total"] == 0
    assert resp_oficio.json()["items"] == []

    resp_bruno = api_client.get(f"/v1/prestadores/{prestador_b_info['prestador_id']}")
    assert resp_bruno.status_code == 200, resp_bruno.text
    bruno = resp_bruno.json()
    assert bruno["oficios"][0]["codigo"] == "gasfiteria"
    oficio_ids = [o["id"] for o in bruno["oficios"]]
    assert oficio_ids == sorted(oficio_ids)
    sector_ids = [s["id"] for s in bruno["sectores"]]
    assert sector_ids == sorted(sector_ids)


def test_validacion_smallint_json_malformado_y_email(
    api_client: httpx.Client,
    auth_a: dict[str, Any],
    prestador_b_info: dict[str, Any],
) -> None:
    resp_oficio = api_client.post(
        "/v1/servicios",
        headers=auth_a["headers"],
        json={
            "prestador_id": prestador_b_info["prestador_id"],
            "oficio_id": 99999,
            "sector_id": prestador_b_info["sector_id"],
            "descripcion": "Oficio fuera de rango smallint",
        },
    )
    assert resp_oficio.status_code == 422, resp_oficio.text
    assert resp_oficio.json()["codigo"] == "VALIDACION"

    resp_sector = api_client.post(
        "/v1/servicios",
        headers=auth_a["headers"],
        json={
            "prestador_id": prestador_b_info["prestador_id"],
            "oficio_id": prestador_b_info["oficio_id"],
            "sector_id": 99999,
            "descripcion": "Sector fuera de rango smallint",
        },
    )
    assert resp_sector.status_code == 422, resp_sector.text
    assert resp_sector.json()["codigo"] == "VALIDACION"

    resp_version = api_client.post(
        f"/v1/servicios/{uuid4()}/revisiones",
        headers=auth_a["headers"],
        json={"tipo": "confirmacion", "version": 99999},
    )
    assert resp_version.status_code == 422, resp_version.text
    assert resp_version.json()["codigo"] == "VALIDACION"

    resp_bad_json_login = api_client.post(
        "/v1/auth/login",
        headers={"Content-Type": "application/json"},
        content=b'{"email": ',
    )
    assert resp_bad_json_login.status_code == 400, resp_bad_json_login.text
    assert resp_bad_json_login.json()["codigo"] == "SOLICITUD_INVALIDA"

    resp_bad_json_srv = api_client.post(
        "/v1/servicios",
        headers={**auth_a["headers"], "Content-Type": "application/json"},
        content=b"{bad json",
    )
    assert resp_bad_json_srv.status_code == 400, resp_bad_json_srv.text
    assert resp_bad_json_srv.json()["codigo"] == "SOLICITUD_INVALIDA"

    resp_bad_email = api_client.post(
        "/v1/auth/login",
        json={"email": "not-an-email", "password": "DemoVeciDato2026!"},
    )
    assert resp_bad_email.status_code == 422, resp_bad_email.text
    assert resp_bad_email.json()["codigo"] == "VALIDACION"

    resp_long_idem = api_client.post(
        "/v1/servicios",
        headers={**auth_a["headers"], "Idempotency-Key": "k" * 129},
        json={
            "prestador_id": prestador_b_info["prestador_id"],
            "oficio_id": prestador_b_info["oficio_id"],
            "sector_id": prestador_b_info["sector_id"],
            "descripcion": "Clave de idempotencia demasiado larga",
        },
    )
    assert resp_long_idem.status_code == 422, resp_long_idem.text
    assert resp_long_idem.json()["codigo"] == "VALIDACION"


def test_idempotencia_concurrente_dos_hilos(
    api_client: httpx.Client,
    auth_a: dict[str, Any],
    prestador_b_info: dict[str, Any],
) -> None:
    idem_key = f"conc-{uuid4()}"
    payload = {
        "prestador_id": prestador_b_info["prestador_id"],
        "oficio_id": prestador_b_info["oficio_id"],
        "sector_id": prestador_b_info["sector_id"],
        "descripcion": f"Prueba concurrencia idempotente ({idem_key[:12]})",
    }
    headers = {**auth_a["headers"], "Idempotency-Key": idem_key}
    barrier = threading.Barrier(2)
    results: list[tuple[int, str | None]] = []
    results_lock = threading.Lock()
    errors: list[BaseException] = []

    def _worker() -> None:
        try:
            with httpx.Client(base_url=api_client.base_url, timeout=15.0) as client:
                barrier.wait(timeout=10.0)
                resp = client.post("/v1/servicios", headers=headers, json=payload)
                srv_id = resp.json().get("id") if resp.status_code == 201 else None
                with results_lock:
                    results.append((resp.status_code, srv_id))
        except BaseException as exc:  # pragma: no cover - falla de test
            with results_lock:
                errors.append(exc)

    threads = [threading.Thread(target=_worker) for _ in range(2)]
    for t in threads:
        t.start()
    for t in threads:
        t.join(timeout=20.0)

    assert not errors, f"Error en hilos concurrentes: {errors}"
    assert len(results) == 2
    assert results[0][0] == 201 and results[1][0] == 201, results
    assert results[0][1] is not None and results[0][1] == results[1][1], results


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
