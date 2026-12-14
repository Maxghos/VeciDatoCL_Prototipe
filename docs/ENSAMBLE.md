# Ensamble post-merge en `main` (C4 · lidera Ian)

Estado integrado en **`main`**: **un APK único compilando** con el flujo completo Login → Lista → Perfil → *Solicitar servicio* → Estado / *Mis trabajos*, conectado por defecto a FastAPI.

## 1. Estructura integrada en `main`

La integración reunió `backend/` + `tests/` (Carril 1), `android/` base (`ui/auth/`, `ui/prestadores/`) (Carril 2) y `ui/servicios/` + `demo/` + `docs/` (Carril 3) sin colisiones entre paquetes Java. El estado vigente de los archivos de proyecto y andamiaje en `main` es:

| Archivo | Estado en `main` |
|---|---|
| `android/settings.gradle`, `android/build.gradle`, `android/gradle.properties`, `android/gradle/`, `android/gradlew*` | Configuración **Gradle en Groovy** (sin archivos `.kts`). |
| `android/app/build.gradle` | Script Groovy con `viewBinding true`, `buildConfig true`, `minSdk 26`, `targetSdk 34`, `compileSdk 34`, **`USE_MOCK = false` por defecto** y **`API_BASE_URL = "http://10.0.2.2:8000/"` por defecto**, parametrizables con **`-PUSE_MOCK=true`** y **`-PAPI_BASE_URL=...`**. Incluye `material`, `lifecycle-viewmodel:2.8.7`, `lifecycle-livedata:2.8.7`, `recyclerview`, `swiperefreshlayout`, `retrofit`, `converter-gson` y `logging-interceptor`. |
| `android/app/src/main/AndroidManifest.xml` | `LoginActivity` como único `LAUNCHER` (`DemoServiciosActivity` omitida del manifest) y todas las pantallas registradas: `CatalogoActivity`, `PerfilPrestadorActivity`, `CrearServicioActivity`, `DetalleServicioActivity` y **`MisServiciosActivity`**. |
| `android/app/src/main/res/` | Recursos base de autenticación/catálogo intactos más los del módulo de servicios (`servicios_colors.xml`, `servicios_styles.xml`, drawables `servicios_*.xml` y layouts propios). |

## 2. Puntos de unión integrados entre carriles

**a) Intent del botón «Solicitar servicio» (`PerfilPrestadorActivity` → `CrearServicioActivity`)** — contrato de `backend/contracts/api_demo.md` §4 (`IntentExtras`):

```java
startActivity(CrearServicioActivity.crearIntent(this,
        prestador.id,               // EXTRA_PRESTADOR_ID     String UUID  (PrestadorItemOut.id)
        prestador.nombre_visible,   // EXTRA_PRESTADOR_NOMBRE String
        oficioIdDelFiltro,          // EXTRA_OFICIO_ID        int (0 = sin preferencia)
        sectorIdDelFiltro));        // EXTRA_SECTOR_ID        int (0 = sin preferencia)
// equivalente con putExtra("EXTRA_PRESTADOR_ID", ...), etc. Los int también se aceptan como String.
```

La pantalla carga `GET /v1/prestadores/{id}` y **solo ofrece los oficios que el prestador declara y los sectores que cubre**, preseleccionando los que llegan en los extras. Así `POST /v1/servicios` cumple siempre la FK `oficio_del_prestador`.

**b) Sesión compartida (`SessionManager` → `SesionServicios`)** — `SessionManager` y `ui/servicios/data/SesionServicios.java` comparten **`SharedPreferences "vecidato_session"`** (clave `"access_token"`). `SesionServicios.obtenerToken(context)` delega directamente en `new SessionManager(context).getAccessToken()`.

**c) Acceso a solicitudes creadas (`CatalogoActivity` → `MisServiciosActivity`)** — El botón **«Mis trabajos»** (`navTrabajos`) de la barra inferior en `CatalogoActivity` abre **`MisServiciosActivity`** (registrada en `AndroidManifest.xml`), que muestra las solicitudes locales y refresca su estado contra `GET /v1/servicios/{id}`.

## 3. Compilación contra API real, remota o respaldo mock

Desde `android/` (en `main`, `USE_MOCK` ya viene en **`false`** por defecto):

- **API real local (por defecto, `http://10.0.2.2:8000/`):**
  ```bash
  ./gradlew assembleDebug
  ```
- **API remota en Render o GitHub Codespaces (`API_BASE_URL` parametrizable):**
  ```bash
  ./gradlew assembleDebug -PAPI_BASE_URL=https://<url>/
  ```
- **APK de respaldo Plan B (`USE_MOCK = true`, sin servidor):**
  ```bash
  ./gradlew assembleDebug -PUSE_MOCK=true
  ```
- **Pruebas unitarias Android (Robolectric + JUnit):**
  ```bash
  ./gradlew testDebugUnitTest
  ```

Para levantar el backend FastAPI localmente (desde la raíz del repo):
1. `uvicorn app.main:app --host 0.0.0.0 --port 8000 --app-dir backend`
2. Verificar en el navegador del emulador: `http://10.0.2.2:8000/docs` (o `/health`).

## 4. Checklist de aceptación en `main`

- [ ] `./gradlew assembleDebug` y `./gradlew testDebugUnitTest` en verde en `main`.
- [ ] Login como Cliente A → lista filtrada → Perfil de B → «Solicitar servicio» abre el formulario **con el nombre de B** y solo sus oficios (`gasfiteria`, `cerrajeria`).
- [ ] Enviar → `DetalleServicioActivity` muestra badge **SOLICITADO**, fecha UTC y hora de Chile del servidor, además del **UUID completo del servicio con acción «Copiar ID»** (copia al portapapeles).
- [ ] Desde `CatalogoActivity`, pulsar **«Mis trabajos»** abre `MisServiciosActivity` con el historial local y permite refrescar estados.
- [ ] Postman *POST /aceptar (B)* (pegando el UUID obtenido con «Copiar ID» en `servicio_id`) → «Actualizar estado» muestra **ACEPTADO** y «Aceptado (fecha del servidor)».
- [ ] Sin servidor encendido, la app muestra un mensaje claro de falta de conexión (con la URL configurada en `BuildConfig.API_BASE_URL`) y no se cierra.

## 5. Contrato verificado contra el backend real

Verificación automatizada con `pytest -c tests/pytest.ini -m evidencia -v tests/test_evidencia.py` (**7/7**: E01, E02, E03, E04, E06, E07, E23) y colección Postman `demo/VeciDatoCL_Demo.json` (**21 requests** y **39/39 aserciones**).

| Elemento | Contrato real | Dónde se usa en Android |
|---|---|---|
| Login | `POST /v1/auth/login` → `{access_token, user_id, rol, nombre_visible}` | `SessionManager` + `SesionServicios` (`"vecidato_session"`) |
| Perfil | `GET /v1/prestadores/{id}` → `oficios[{id,codigo,nombre}]`, `sectores[{id,nombre}]` | `PrestadorPublico` (desplegables) |
| Crear | `POST /v1/servicios` `{prestador_id, oficio_id:int, sector_id:int, descripcion}` + `Idempotency-Key` | `CrearServicioRequest` (sin `cliente_id`) |
| Servicio | `id`, `estado_servicio`, `creado_en`, `aceptado_en`, `prestador_nombre`, `oficio_nombre`, `sector_nombre` | `Servicio`, `DetalleServicioActivity` (incl. «Copiar ID» de UUID completo), `MisServiciosActivity` (vía «Mis trabajos») |
| Errores | `{codigo, mensaje, detalle}`; códigos `NO_AUTENTICADO`, `PROHIBIDO`, `NO_ENCONTRADO`, `CONFLICTO_ESTADO`, `PARTES_IGUALES`, `VALIDACION` | `ApiErrorParser`, `ApiError.mensajeUsuario()` |
| Cancelar | **No existe** en la demo (404) | Botón oculto: `ServiciosRepoProvider.CANCELAR_HABILITADO = false` |
