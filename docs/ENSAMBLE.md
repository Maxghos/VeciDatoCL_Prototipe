# Ensamble del 14–15 de diciembre (C4 · lidera Ian)

Objetivo: **un APK único compilando en `main`** con el flujo Login → Lista → Perfil → *Solicitar servicio* → Estado, conectado a FastAPI.

## 1. Merge de ramas

```bash
git checkout main && git pull
git merge --no-ff origin/feat/android-catalogo     # Walter: base del proyecto, network/, ui/auth/, ui/prestadores/
git merge --no-ff origin/feat/android-servicios    # Ian: ui/servicios/, demo/
```

Las carpetas de código no se tocan entre carriles (**cero conflictos** en `.java`). Solo pueden chocar los archivos de **andamiaje** del carril 3, marcados con el comentario `ANDAMIAJE` en su cabecera. Regla: **gana la versión de Walter** y se le agrega lo del carril 3:

| Archivo | Qué hacer |
|---|---|
| `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/`, `gradlew*` | `git checkout --ours <archivo>` (versión de Walter ya en `main`). |
| `app/build.gradle.kts` | Versión de Walter + verificar que tenga: `viewBinding = true`, `buildConfig = true`, `minSdk ≥ 26`, los `buildConfigField` `USE_MOCK` y `API_BASE_URL`, y las dependencias `material`, `lifecycle-viewmodel`, `lifecycle-livedata`, `recyclerview`, `swiperefreshlayout`, `retrofit`, `converter-gson`, `logging-interceptor`. |
| `AndroidManifest.xml` | Versión de Walter + copiar las `<activity>` marcadas **CARRIL 3** (`CrearServicioActivity`, `DetalleServicioActivity`, `MisServiciosActivity`). `DemoServiciosActivity` se agrega **sin** `intent-filter` LAUNCHER (o se omite). |
| `res/values/strings.xml`, `colors.xml`, `themes.xml`, `res/xml/network_security_config.xml` | `git checkout --ours` (Walter). Los recursos propios del carril 3 usan prefijo `servicios_` y no chocan. |

> Si el paquete base de Walter **no** es `cl.utem.vecidatocl`, mover `ui/servicios/` a su paquete con *Refactor → Move* en Android Studio (actualiza imports de `BuildConfig`, `R` y `databinding` automáticamente).

## 2. Los dos puntos de unión entre carriles

**a) Intent del botón «Solicitar servicio» (Perfil de Walter → Ian)** — contrato de `backend/contracts/api_demo.md` §4:

```java
startActivity(CrearServicioActivity.crearIntent(this,
        prestador.id,               // EXTRA_PRESTADOR_ID     String UUID  (PrestadorItemOut.id)
        prestador.nombre_visible,   // EXTRA_PRESTADOR_NOMBRE String
        oficioIdDelFiltro,          // EXTRA_OFICIO_ID        int (0 = sin preferencia)
        sectorIdDelFiltro));        // EXTRA_SECTOR_ID        int (0 = sin preferencia)
// equivalente con putExtra("EXTRA_PRESTADOR_ID", ...), etc. Los int también se aceptan como String.
```

La pantalla carga `GET /v1/prestadores/{id}` y **solo ofrece los oficios que el prestador declara y los sectores que cubre**,
preseleccionando los que llegan en los extras. Así `POST /v1/servicios` nunca falla por la FK `oficio_del_prestador`.

**b) Sesión (Login de Walter → Ian)** — `ui/servicios/data/SesionServicios.java` lee el `access_token` de
`POST /v1/auth/login` desde `SharedPreferences "vecidato_sesion"`, clave `"access_token"`. Si el Login de Walter lo guarda
en otro lugar, cambiar **solo** `obtenerToken()` para delegar en su `SessionManager`.

## 3. Pasar a la API real

1. `app/build.gradle.kts` → `buildConfigField("boolean", "USE_MOCK", "false")`.
2. Maximiliano (desde la raíz del repo): `uvicorn app.main:app --host 0.0.0.0 --port 8000 --app-dir backend`.
3. Verificar en el navegador del emulador: `http://10.0.2.2:8000/docs`.
4. *Build → Rebuild Project* → Run. Antes del merge se puede probar solo con el laboratorio: «Iniciar sesión (laboratorio)»
   con `cliente.a@demo.vecidato.cl` / `DemoVeciDato2026!` y pegar el UUID de Prestador B (sale en `GET /v1/prestadores`).

## 4. Checklist de aceptación (marcar en el PR de ensamble)

- [ ] `./gradlew assembleDebug` y `./gradlew testDebugUnitTest` en verde en `main`.
- [ ] Login como Cliente A → lista filtrada → Perfil de B → «Solicitar servicio» abre el formulario **con el nombre de B** y solo sus oficios (gasfitería, cerrajería).
- [ ] Enviar → pantalla de estado con badge **SOLICITADO** y fecha UTC del servidor.
- [ ] Postman *POST /aceptar (B)* → «Actualizar estado» muestra **ACEPTADO** y la fecha «Aceptado (fecha del servidor)».
- [ ] Sin servidor encendido, la app muestra «No hay conexión con el servidor…» y no se cierra.

## 5. Contrato verificado contra el backend real (`feat/backend-api`)

El 12 dic. se levantó el backend de Maximiliano en local (PostgreSQL 16 + `seed_demo`) y se comprobó:
`pytest -m evidencia` 7/7, colección Postman 20/20 requests y 37/37 aserciones.

| Elemento | Contrato real | Dónde se usa en Android |
|---|---|---|
| Login | `POST /v1/auth/login` → `{access_token, user_id, rol, nombre_visible}` | `SesionServicios`, laboratorio |
| Perfil | `GET /v1/prestadores/{id}` → `oficios[{id,codigo,nombre}]`, `sectores[{id,nombre}]` | `PrestadorPublico` (desplegables) |
| Crear | `POST /v1/servicios` `{prestador_id, oficio_id:int, sector_id:int, descripcion}` + `Idempotency-Key` | `CrearServicioRequest` (sin `cliente_id`) |
| Servicio | `estado_servicio`, `creado_en`, `aceptado_en`, `prestador_nombre`, `oficio_nombre`, `sector_nombre` | `Servicio`, `DetalleServicioActivity` |
| Errores | `{codigo, mensaje, detalle}`; códigos `NO_AUTENTICADO`, `PROHIBIDO`, `NO_ENCONTRADO`, `CONFLICTO_ESTADO`, `PARTES_IGUALES`, `VALIDACION` | `ApiErrorParser`, `ApiError.mensajeUsuario()` |
| Cancelar | **No existe** en la demo (404) | Botón oculto: `ServiciosRepoProvider.CANCELAR_HABILITADO = false` |
