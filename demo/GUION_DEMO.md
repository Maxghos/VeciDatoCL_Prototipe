# Guion de la demostración en vivo — VeciDatoCL (18 dic. · 10 minutos)

**Roles fijos**
- **Ian** — moderador y cronómetro; opera Postman (Prestador B y bloqueos) y presenta las pantallas de servicios.
- **Walter** — opera el emulador Android (Login, lista, perfil) y corre pytest.
- **Maximiliano** — explica el backend (FastAPI + Supabase) y muestra el panel de Supabase.

**Pantallas abiertas antes de empezar:** emulador (app con sesión cerrada) · Postman (colección `VeciDatoCL_Demo.json`, carpeta 0 ya ejecutada) · Swagger `localhost:8000/docs` · panel Supabase (tablas `servicios` y `eventos`) · terminal en `tests/`.

---

| Tiempo | Paso | Quién habla / opera | Acción en vivo | Qué se valida |
|---|---|---|---|---|
| 0:00–1:00 | Apertura | Ian | Problema (vecinos de Puente Alto sin forma confiable de encontrar oficios) y arquitectura: Android → FastAPI → Supabase. | Contexto |
| 1:00–2:30 | 1 · Login y catálogo | Walter (emulador) | Login como **Cliente A** → lista de prestadores → filtrar por oficio y sector de Puente Alto. | JWT + vistas públicas sin teléfono |
| 2:30–4:00 | 2 · Crear solicitud | Ian explica, Walter opera | Abrir perfil de **Prestador B** → «Solicitar servicio» → elegir oficio, sector, escribir descripción → **Enviar**. Mostrar badge **SOLICITADO** y fecha UTC. | `POST /v1/servicios` → estado `solicitado`, fecha UTC del servidor |
| 4:00–5:00 | 3 · Aceptación | Ian (Postman) + Walter (emulador) | Copiar el id del servicio (o usar el de Postman) → ejecutar **«POST /aceptar (B)»** → en el emulador pulsar **«Actualizar estado»** → badge **ACEPTADO**. | Transición transaccional reflejada en vivo |
| 5:00–7:00 | 4 · Bloqueos | Maximiliano explica, Ian ejecuta | Carpeta **3 · Bloqueos en vivo**: **E02** (B intenta crear un servicio a nombre de A → 403), **E03** (409 PARTES_IGUALES), **E06** (Tercero C → 403 PROHIBIDO). Si sobra tiempo: E04 y E07. Mostrar los tests en verde de Postman. | Actor desde token, 409 y 403 |
| 7:00–8:00 | 5 · Persistencia | Maximiliano | Panel Supabase: fila nueva en `servicios` (estado `aceptado`) y registros automáticos en `eventos`. | PostgreSQL 16 + bitácora inmutable |
| 8:00–9:00 | 6 · Pruebas automáticas | Walter | `pytest -m evidencia` → **7/7 aprobados** y pendientes declarados. | Verificación reproducible |
| 9:00–10:00 | Cierre | Ian | Qué queda para TT2 (imágenes, IA/Ollama, corpus, k6) + preguntas. | Alcance honesto |

---

## Frases clave (para no improvisar)

- **Paso 2 (Ian):** «La fecha que ven no la pone el teléfono: la asigna el servidor en UTC; abajo se muestra su equivalente en hora de Chile.»
- **Paso 3 (Ian):** «Ahora Prestador B acepta desde su cuenta. La app no se entera sola: el cliente pulsa *Actualizar estado* y consulta `GET /v1/servicios/{id}`.»
- **Paso 4 (Maximiliano):** «El backend nunca confía en el cuerpo de la petición para saber quién es el usuario: el actor sale siempre del JWT. Por eso en E02 Prestador B no puede crear un servicio a nombre de Cliente A.»
- **Cierre (Ian):** «Todo lo que vieron corre contra la base real; lo que no mostramos está declarado como pendiente para TT2.»

## Checklist T-30 minutos

- [ ] PC y emulador en la **misma** máquina; FastAPI con `uvicorn app.main:app --host 0.0.0.0 --port 8000 --app-dir backend`.
- [ ] En el emulador, `http://10.0.2.2:8000/docs` abre (navegador del emulador).
- [ ] APK instalado con `USE_MOCK = false`; sesión cerrada.
- [ ] Postman: environment **VeciDatoCL · Local** seleccionado, carpeta **0 · Preparación** ejecutada (tokens frescos: duran 1 h).
- [ ] Supabase abierto y con sesión iniciada; filtro por la tabla `servicios`.
- [ ] Video de respaldo (2 min) descargado **localmente** (no depender del WiFi del aula).
- [ ] APK de respaldo compilado con `USE_MOCK = true` instalado en un segundo emulador/teléfono.

## Si algo falla en vivo (Plan B)

| Falla | Qué hacer (sin detener la presentación) |
|---|---|
| La app no conecta con la API | Seguir el flujo en Swagger/Postman y mostrar la app en el APK de respaldo (`USE_MOCK = true`, botón «Prestador acepta»). |
| Token vencido (401 en Postman) | Re-ejecutar la carpeta **0 · Preparación** (5 segundos). |
| Se cae la red del aula | Reproducir el video de respaldo de 2 minutos y pasar al paso 6 (pytest es local). |
| Falta tiempo | Recorte 1: omitir `PATCH /v1/me`, `PUT /v1/me/prestador` y `/cancelar` (ya fuera de la demo). Recorte 2: Prestador B acepta siempre desde Postman. **Nunca recortar:** Login A + Lista con filtros + Crear solicitud + Aceptar B + E02/E03/E06 + fila en Supabase. |
