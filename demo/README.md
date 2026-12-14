# Kit Demo (Carril 3 · Ian Tseng)

| Archivo | Para qué |
|---|---|
| `VeciDatoCL_Demo.json` | Colección Postman v2.1 (también se importa en **Bruno**: *Import → Postman Collection*). **21 requests** con **39 aserciones** automáticas. |
| `VeciDatoCL_Local.postman_environment.json` | Variables: `base_url` (`http://localhost:8000` por defecto), correos de las cuentas demo y `demo_password` (la del seed). |
| `GUION_DEMO.md` | Guion cronometrado de 10 minutos, roles, checklist y Plan B. |

## Estructura de la colección

| Carpeta | Requests | Valida |
|---|---|---|
| 0 · Preparación | Login A, B, C (`POST /v1/auth/login`) · `GET /v1/oficios` · `GET /v1/sectores` · `GET /v1/prestadores/{id_b}` | Guarda `token_*` e `id_*`; catálogo de 4 oficios; sectores de Puente Alto; perfil público sin teléfono y puebla `oficio_id` (preferencia `gasfiteria`), `oficio_codigo` y `sector_id` |
| 1 · Flujo principal | `GET /v1/prestadores?oficio&sector` · `POST /v1/servicios` · `GET /v1/servicios/{id}` | Sin teléfono en vistas públicas; usa un oficio que B declara; `solicitado`; cliente = actor del token; `creado_en` UTC |
| 2 · Prestador B acepta | `POST /aceptar` (B) · `GET` (A ve `aceptado`) | Transición de la Tabla 12 y `aceptado_en` |
| 3 · Bloqueos en vivo | **E02** (403) · **E03** (409 `PARTES_IGUALES`) · **E04** (409 evidencia antes de aceptar) · **E06** (403 lectura y revisión de tercero) · **E07** (403 `autor_id` adulterado) · **E23** (405/403 `PATCH cliente_id` inmutable + verificación `GET`) · sin token (401) · aceptar dos veces (409) | Seguridad y reglas de negocio |

Los casos E02, E03, E04, E06, E07 y E23 son los mismos que valida `tests/test_evidencia.py` de Maximiliano.

## Uso

1. Postman → *Import* → los dos `.json`. Seleccionar el environment **VeciDatoCL · Local**.
2. Actualizar `base_url` en `demo/VeciDatoCL_Local.postman_environment.json` (o en Postman) según el backend que vayas a usar:
   - **Local:** `http://localhost:8000`
   - **GitHub Codespaces:** `https://<tu-codespace>-8000.app.github.dev`
   - **Render:** `https://<tu-app>.onrender.com`
3. Ejecutar en orden (o *Run collection*). La carpeta **0 · Preparación** deja listos `token_*`, `id_*`, `oficio_id`, `oficio_codigo` y `sector_id` (además, la colección trae valores por defecto `oficio_id = "2"`, `oficio_codigo = "gasfiteria"`, `sector_id = "1"`).
4. Para aceptar (o probar la carpeta **3 · Bloqueos en vivo**) sobre un servicio creado **desde la app Android**: pulsar **«Copiar ID»** en `DetalleServicioActivity` (o, si se copia desde la base de datos, ordenar la tabla `servicios` por `creado_en DESC` en Supabase Table Editor), pegar el UUID en la variable de colección `servicio_id` y ejecutar **POST /aceptar (B)**.
5. Los tokens duran 1 hora: si algo responde 401, volver a ejecutar la carpeta **0 · Preparación**.

Por línea de comandos:

```bash
npx newman run demo/VeciDatoCL_Demo.json -e demo/VeciDatoCL_Local.postman_environment.json
```

> Colección actualizada a **21 requests** (22 peticiones HTTP en Newman por el `GET` de verificación en E23) y **39/39 aserciones**. La colección crea servicios nuevos en cada corrida; se puede repetir.
