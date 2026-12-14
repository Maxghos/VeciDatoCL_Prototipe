# VeciDatoCL · Backend REST API (Demo TT1)

Implementación del **Carril 1** (FastAPI + PostgreSQL 16 / Supabase + `pytest`) sobre `schema.sql` v1.1 intacto.  
El contrato JSON completo de las 9 rutas está documentado en [`contracts/api_demo.md`](./contracts/api_demo.md).

## Estructura

```text
backend/
├── app/
│   ├── auth.py            # Proxy Supabase Auth / JWT HS256 & JWKS
│   ├── config.py          # Configuración vía pydantic-settings
│   ├── db.py              # Pool psycopg 3 (compatible con PgBouncer Pooler)
│   ├── errors.py          # Traductor SQLSTATE → HTTP (Tabla 15)
│   ├── idempotency.py     # Idempotency-Key en memoria con TTL
│   ├── main.py            # FastAPI + /health + Swagger /docs
│   ├── schemas.py         # DTOs Pydantic v2
│   └── routers/           # auth, catalogo y servicios (9 rutas mínimas)
├── contracts/
│   └── api_demo.md        # Contrato congelado para Android y Postman
├── scripts/
│   └── seed_demo.py       # Seed idempotente (local o Supabase)
├── sql/
│   ├── schema.sql         # Copia exacta e intacta del esquema TT1 (74/74)
│   ├── local_auth_shim.sql
│   └── seed_demo.sql
├── docker-compose.local.yml
├── requirements.txt
└── .env.example
```

## 1. Instalación de dependencias

```bash
python3 -m venv backend/.venv
source backend/.venv/bin/activate
pip install -r backend/requirements.txt
```

## 2. Opción A — Desarrollo y pruebas locales con Docker (PostgreSQL 16)

1. Levantar la base local y copiar la plantilla de entorno:
   ```bash
   cp backend/.env.example backend/.env
   docker compose -f backend/docker-compose.local.yml up -d
   ```
2. Aplicar `schema.sql` intacto y poblar usuarios/catálogo de demostración:
   ```bash
   python backend/scripts/seed_demo.py --mode local --init-schema
   ```
3. Iniciar FastAPI en `http://0.0.0.0:8000` (desde `backend/`):
   ```bash
   uvicorn app.main:app --host 0.0.0.0 --port 8000 --app-dir backend
   ```
4. Ejecutar la suite automatizada de evidencia (`7/7` en verde):
   ```bash
   pytest -c tests/pytest.ini -m evidencia -v tests/test_evidencia.py
   ```

## 3. Opción B — Conexión a Supabase Cloud (Demo)

1. Crear proyecto en Supabase y ejecutar `backend/sql/schema.sql` intacto en el **SQL Editor**.
2. Configurar `backend/.env` (nunca versionar este archivo):
   ```ini
   AUTH_MODE=supabase
   DATABASE_URL=postgresql://postgres.<REF>:<PASSWORD>@aws-0-sa-east-1.pooler.supabase.com:6543/postgres?sslmode=require
   SUPABASE_URL=https://<REF>.supabase.co
   SUPABASE_ANON_KEY=<anon-key>
   SUPABASE_SERVICE_ROLE_KEY=<service-role-key>
   SUPABASE_JWT_SECRET=
   ```
3. Crear los usuarios en Supabase Auth y poblar catálogos/perfiles:
   ```bash
   python backend/scripts/seed_demo.py --mode supabase
   ```
4. Levantar `uvicorn` y verificar Swagger en `http://localhost:8000/docs` y `pytest -c tests/pytest.ini -m evidencia -v tests/test_evidencia.py`.

## 4. Opción C — Despliegue en Render o GitHub Codespaces

Para exponer el backend conectado a Supabase Cloud hacia Android sin depender de la red local:

1. Configurar las variables de entorno directamente en el panel de **Render** (*Environment*) o en **GitHub Codespaces** (*Secrets*), **sin crear ni subir archivos `.env` al repositorio** (nunca hacer commit de `.env`):
   - `AUTH_MODE=supabase`
   - `DATABASE_URL`: URI del Pooler de Supabase **con `?sslmode=require` al final** (obligatorio en entornos cloud).
   - `SUPABASE_URL`
   - `SUPABASE_ANON_KEY`
   - `SUPABASE_SERVICE_ROLE_KEY`
   - `WEB_CONCURRENCY=1`: mantener **1 solo worker** (`--workers 1`), ya que `IdempotencyStore` vive en memoria de proceso en TT1.
2. Usar como comando de arranque (en Render instalar con `pip install -r backend/requirements.txt` y abrir el puerto que inyecta `${PORT}`):
   - Si el **Root Directory** es la raíz del repositorio (o en Codespaces):
     ```bash
     uvicorn app.main:app --host 0.0.0.0 --port ${PORT:-8000} --workers 1 --app-dir backend
     ```
   - Si configuraste `backend` como **Root Directory** en Render, omite `--app-dir backend`:
     ```bash
     uvicorn app.main:app --host 0.0.0.0 --port ${PORT:-8000} --workers 1
     ```
3. Verificar `GET /health` (`{"status":"ok","db":"ok","auth_mode":"supabase"}`) y, en Codespaces, marcar el puerto `8000` como **Public** antes de compilar el APK con `-PAPI_BASE_URL=https://<tu-url>/`.

