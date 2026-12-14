# Kit Demo (Carril 3 · Ian Tseng)

| Archivo | Para qué |
|---|---|
| `VeciDatoCL_Demo.json` | Colección Postman v2.1 (también se importa en **Bruno**: *Import → Postman Collection*). 20 requests con tests automáticos. |
| `VeciDatoCL_Local.postman_environment.json` | Variables: `base_url` (`http://localhost:8000`), correos de las cuentas demo y `demo_password` (la del seed). |
| `GUION_DEMO.md` | Guion cronometrado de 10 minutos, roles, checklist y Plan B. |

## Estructura de la colección

| Carpeta | Requests | Valida |
|---|---|---|
| 0 · Preparación | Login A, B, C (`POST /v1/auth/login`) · `GET /v1/oficios` · `GET /v1/sectores` | Guarda `token_*` e `id_*`; catálogo de 4 oficios; sectores de Puente Alto |
| 1 · Flujo principal | `GET /v1/prestadores/{id_b}` · `GET /v1/prestadores?oficio&sector` · `POST /v1/servicios` · `GET /v1/servicios/{id}` | Sin teléfono en vistas públicas; usa un oficio que B declara; `solicitado`; cliente = actor del token; `creado_en` UTC |
| 2 · Prestador B acepta | `POST /aceptar` (B) · `GET` (A ve `aceptado`) | Transición de la Tabla 12 y `aceptado_en` |
| 3 · Bloqueos en vivo | **E02** (403) · **E03** (409 `PARTES_IGUALES`) · **E04** (409 evidencia antes de aceptar) · **E06** (403 lectura y revisión de tercero) · **E07** (403 `autor_id` adulterado) · sin token (401) · aceptar dos veces (409) | Seguridad y reglas de negocio |

Los casos E02, E03, E04, E06 y E07 son los mismos que valida `tests/test_evidencia.py` de Maximiliano.

## Uso

1. Postman → *Import* → los dos `.json`. Seleccionar el environment **VeciDatoCL · Local**.
2. Ejecutar en orden (o *Run collection*). Las variables se encadenan solas.
3. Para aceptar un servicio creado **desde la app Android**: copiar su id en la variable de colección `servicio_id`
   y ejecutar solo *POST /aceptar (B)*.
4. Los tokens duran 1 hora: si algo responde 401, volver a ejecutar la carpeta **0 · Preparación**.

Por línea de comandos:

```bash
npx newman run demo/VeciDatoCL_Demo.json -e demo/VeciDatoCL_Local.postman_environment.json
```

> Verificada el 12 dic. contra el backend real de `feat/backend-api` (PostgreSQL 16 local + `seed_demo`):
> **20/20 requests y 37/37 aserciones en verde**. La colección crea servicios nuevos en cada corrida; se puede repetir.
