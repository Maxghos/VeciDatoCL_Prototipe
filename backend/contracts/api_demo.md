# Contrato Congelado de la API REST — VeciDatoCL (Demo TT1)

**Alineado con:** Informe Final TT1 (`schema.sql` v1.1, Tablas 12, 14, 15 y 35) y *Plan de Trabajo Ajustado* (entrega 18 de diciembre de 2026).  
**Base URL en emulador Android:** `http://10.0.2.2:8000` (local del equipo host)  
**Base URL en Swagger / Postman / pytest:** `http://localhost:8000`

---

## 1. Reglas Generales del Contrato

1. **Formato:** `Content-Type: application/json; charset=utf-8`.
2. **Autenticación:** Las rutas protegidas requieren cabecera `Authorization: Bearer <access_token>`. El servidor deriva siempre `actor_id` y `rol` del token JWT (nunca del cuerpo JSON).
3. **Idempotencia:** `POST /v1/servicios` soporta cabecera opcional `Idempotency-Key: <uuid>`. Si se repite la misma clave con el mismo cuerpo devuelve la respuesta `201` original sin duplicar filas; si cambia el cuerpo devuelve `409 CONFLICTO_ESTADO`.
4. **Formato uniforme de error (Tabla 15):**
   ```json
   {
     "codigo": "CONFLICTO_ESTADO",
     "mensaje": "Descripción legible del error.",
     "detalle": null
   }
   ```

### Catálogo de Códigos de Error HTTP (Tabla 15)

| HTTP | `codigo` | Cuándo ocurre |
|---|---|---|
| `400` | `SOLICITUD_INVALIDA` | JSON mal formado o solicitud inválida. |
| `401` | `NO_AUTENTICADO` | Falta Bearer JWT, firma inválida o token expirado / credenciales malas. |
| `403` | `PROHIBIDO` | El rol o actor del token no corresponde al recurso, o intento de suplantación (`E02`, `E06`, `E07`). |
| `404` | `NO_ENCONTRADO` | Prestador o servicio inexistente o no publicado. |
| `409` | `CONFLICTO_ESTADO` | Transición inválida (`E04` evidencia antes de aceptar, aceptar un servicio rechazado, etc.). |
| `409` | `VERSION_NO_VIGENTE` | Revisión sobre una versión ya reemplazada. |
| `409` | `PARTES_IGUALES` | `cliente_id == prestador_id` (`E03`). |
| `409` | `DUPLICADO` | Registro duplicado por unicidad. |
| `422` | `VALIDACION` | Campos fuera de dominio (`descripcion` < 3 o > 500) u oficio no declarado por el prestador. |
| `501` | `NO_IMPLEMENTADO_TT2` | Stub de carga de archivos cuando el servicio ya está aceptado (Storage queda para TT2). |

---

## 2. Cuentas de Demostración (Seed)

Contraseña por defecto (configurable con `DEMO_USER_PASSWORD`): `DemoVeciDato2026!`

| Alias | Email | Rol | Uso en Demo |
|---|---|---|---|
| **Cliente A** | `cliente.a@demo.vecidato.cl` | `cliente` | Login en Android, filtro catálogo, crea solicitud |
| **Prestador B** | `prestador.b@demo.vecidato.cl` | `prestador` | Ofrece `gasfiteria` y `cerrajeria`; acepta en Swagger/Postman; prueba `E02`, `E03`, `E04`, `E07` |
| **Tercero C** | `tercero.c@demo.vecidato.cl` | `cliente` | Prueba bloqueo de tercero `E06` |
| **ADM** | `admin@demo.vecidato.cl` | `admin` | Verificación de permisos administrativos |

---

## 3. Contrato de las 9 Rutas Mínimas

### 1) `POST /v1/auth/login` (Pública)
**Request:**
```json
{
  "email": "cliente.a@demo.vecidato.cl",
  "password": "DemoVeciDato2026!"
}
```
**Response `200 OK`:**
```json
{
  "access_token": "eyJ...",
  "token_type": "bearer",
  "user_id": "2c8d0c7e-...",
  "rol": "cliente",
  "nombre_visible": "Ana Cliente"
}
```

### 2) `GET /v1/oficios` (Pública)
**Response `200 OK`:**
```json
[
  { "id": 1, "codigo": "carpinteria", "nombre": "Carpintería" },
  { "id": 2, "codigo": "gasfiteria", "nombre": "Gasfitería sanitaria" },
  { "id": 3, "codigo": "pintura", "nombre": "Pintura" },
  { "id": 4, "codigo": "cerrajeria", "nombre": "Cerrajería" }
]
```

### 3) `GET /v1/sectores` (Pública)
**Response `200 OK`:**
```json
[
  { "id": 1, "nombre": "Plaza de Puente Alto", "comuna": "Puente Alto" },
  { "id": 2, "nombre": "Las Vizcachas", "comuna": "Puente Alto" }
]
```

### 4) `GET /v1/prestadores?oficio=&sector=&page=1&size=20` (Pública)
- `oficio` (opcional): código string (`gasfiteria`) o `id` numérico (`2`).
- `sector` (opcional): `id` numérico del sector (`1`).
- **Nunca expone `telefono_e164`.**

**Response `200 OK`:**
```json
{
  "items": [
    {
      "id": "a91b...",
      "nombre_visible": "Bruno Gasfiter",
      "descripcion": "Gasfiter sanitario y cerrajero con experiencia en Puente Alto.",
      "oficios": [
        { "id": 2, "codigo": "gasfiteria", "nombre": "Gasfitería sanitaria" },
        { "id": 4, "codigo": "cerrajeria", "nombre": "Cerrajería" }
      ],
      "sectores": [
        { "id": 1, "nombre": "Plaza de Puente Alto" },
        { "id": 2, "nombre": "Las Vizcachas" }
      ],
      "promedio": null,
      "n_valoraciones": 0,
      "trabajos_registrados": 0,
      "trabajos_confirmados": 0
    }
  ],
  "page": 1,
  "size": 20,
  "total": 1
}
```

### 5) `GET /v1/prestadores/{id}` (Pública)
Devuelve un objeto con exactamente la misma estructura que cada elemento de `items[]` en la ruta 4 (incluye `oficios[]` y `sectores[]` declarados; **sin teléfono**). Si no existe o no está publicado → `404 NO_ENCONTRADO`.

### 6) `POST /v1/servicios` (Bearer JWT · `cliente` o `prestador` distinto del destino)
- Acepta `oficio_id` (`int`, alineado con `EXTRA_OFICIO_ID` del Intent de Android) como campo principal, y también el alias `oficio` (`codigo` string, compatible con Tabla 14).
- Si se envía `cliente_id` distinto del `sub` del JWT → `403 PROHIBIDO` (`E02`).
- Si `prestador_id == actor.id` → `409 PARTES_IGUALES` (`E03`).

**Request:**
```json
{
  "prestador_id": "a91b...",
  "oficio_id": 2,
  "sector_id": 1,
  "descripcion": "Fuga bajo el lavaplatos de la cocina."
}
```
**Response `201 Created`:**
```json
{
  "id": "f47a...",
  "cliente_id": "2c8d...",
  "prestador_id": "a91b...",
  "prestador_nombre": "Bruno Gasfiter",
  "oficio_id": 2,
  "oficio_codigo": "gasfiteria",
  "oficio_nombre": "Gasfitería sanitaria",
  "sector_id": 1,
  "sector_nombre": "Plaza de Puente Alto",
  "descripcion": "Fuga bajo el lavaplatos de la cocina.",
  "estado_servicio": "solicitado",
  "estado_evidencia": "sin_evidencia",
  "version_vigente": null,
  "publicado": true,
  "creado_en": "2026-12-07T17:30:00.123456+00:00",
  "aceptado_en": null
}
```

### 7) `GET /v1/servicios/{id}` (Bearer JWT · solo partes asociadas o `admin`)
Devuelve el mismo objeto de servicio extendido con:
```json
{
  "...": "...",
  "versiones": [],
  "revisiones": [],
  "replicas": [],
  "valoracion": null
}
```
Un tercero autenticado recibe `403 PROHIBIDO`.

### 8) `POST /v1/servicios/{id}/aceptar` y `POST /v1/servicios/{id}/rechazar` (Bearer JWT · solo prestador asociado)
- Sin cuerpo requerido.
- Responde `200 OK` con el objeto `ServicioOut` actualizado (`estado_servicio: "aceptado"` + `aceptado_en` UTC, o `"rechazado"`).
- Cualquier transición inválida → `409 CONFLICTO_ESTADO`.

### 9a) Stub `POST /v1/servicios/{id}/evidencias` (Bearer JWT · prestador asociado · Caso `E04`)
- Si el servicio está en `solicitado` → **`409 CONFLICTO_ESTADO`** (demostración en vivo de `E04` sin Storage).
- Si el servicio ya está `aceptado` → `501 NO_IMPLEMENTADO_TT2`.

### 9b) `POST /v1/servicios/{id}/revisiones` (Bearer JWT · cliente asociado · Casos `E06`/`E07`)
- Invoca `revisar()` real de `schema.sql` derivando siempre `p_actor` del JWT (ignora cualquier `autor_id` enviado en el cuerpo).
**Request:**
```json
{
  "tipo": "confirmacion",
  "version": 1,
  "texto": null
}
```
- Tercero C (`E06`) o Prestador B con `autor_id` adulterado (`E07`) → **`403 PROHIBIDO` real desde PostgreSQL 16**.

---

## 4. Contrato de Intent Android (Walter → Ian)

Al pulsar **«Solicitar servicio»** desde `PerfilPrestadorActivity` hacia `CrearServicioActivity`, enviar:
- `EXTRA_PRESTADOR_ID` (`String` UUID — `PrestadorItemOut.id`)
- `EXTRA_PRESTADOR_NOMBRE` (`String` — `PrestadorItemOut.nombre_visible`)
- `EXTRA_OFICIO_ID` (`int` — `OficioOut.id` elegido del filtro o del primer oficio declarado)
- `EXTRA_SECTOR_ID` (`int` — `SectorRefOut.id` del sector elegido o del primer sector de cobertura)

Esto garantiza que `POST /v1/servicios` cumpla siempre la clave foránea compuesta `oficio_del_prestador (prestador_id, oficio_id)` de `schema.sql`.

## Rutas de la vista del prestador (agregadas 14-12)

| Método y ruta | Quién | Respuesta |
|---|---|---|
| `GET /v1/servicios?page=1&size=20` | autenticado (lista lo recibido como prestador) | `[ServicioOut]`, más recientes primero |
| `GET /v1/perfil/prestador` | rol prestador | `{nombre_visible, telefono, descripcion, oficio_ids, sector_ids}` |
| `PUT /v1/perfil/prestador` | rol prestador | mismo cuerpo; `409` si quita un rubro con solicitudes |

El teléfono solo lo ve su dueño: las rutas públicas de prestadores no lo entregan.
