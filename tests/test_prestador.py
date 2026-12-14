"""Vista del prestador: solicitudes recibidas y edición de su perfil."""

from __future__ import annotations

import uuid


def _crear(api_client, auth_a, auth_b) -> str:
    r = api_client.post(
        "/v1/servicios",
        headers={**auth_a["headers"], "Idempotency-Key": str(uuid.uuid4())},
        json={"prestador_id": auth_b["user_id"], "oficio_id": 2, "sector_id": 1,
              "descripcion": "Fuga bajo el lavaplatos"},
    )
    assert r.status_code == 201, r.text
    return r.json()["id"]


def test_prestador_ve_sus_solicitudes(api_client, auth_a, auth_b, auth_c):
    servicio_id = _crear(api_client, auth_a, auth_b)
    recibidas = api_client.get("/v1/servicios", headers=auth_b["headers"]).json()
    assert servicio_id in [s["id"] for s in recibidas]
    assert all(s["prestador_id"] == auth_b["user_id"] for s in recibidas)
    assert api_client.get("/v1/servicios", headers=auth_c["headers"]).json() == []
    assert api_client.get("/v1/servicios").status_code == 401


def test_perfil_del_prestador(api_client, auth_a, auth_b):
    url = "/v1/perfil/prestador"
    assert api_client.get(url, headers=auth_a["headers"]).status_code == 403
    original = api_client.get(url, headers=auth_b["headers"]).json()
    _crear(api_client, auth_a, auth_b)
    try:
        nuevo = {**original, "telefono": "+56987654321", "descripcion": "Atiendo urgencias",
                 "sector_ids": [1, 3, 6]}
        r = api_client.put(url, headers=auth_b["headers"], json=nuevo)
        assert r.status_code == 200, r.text
        assert r.json()["sector_ids"] == [1, 3, 6]

        publico = api_client.get(f"/v1/prestadores/{auth_b['user_id']}").json()
        assert publico["descripcion"] == "Atiendo urgencias"
        assert "telefono" not in publico

        sin_gasfiteria = {**nuevo, "oficio_ids": [4]}
        assert api_client.put(url, headers=auth_b["headers"], json=sin_gasfiteria).status_code == 409
        mal_fono = {**nuevo, "telefono": "123"}
        assert api_client.put(url, headers=auth_b["headers"], json=mal_fono).status_code == 422
    finally:
        assert api_client.put(url, headers=auth_b["headers"], json=original).status_code == 200
