# VeciDatoCL — Aplicación Android (Java · Demo TT1)

Cliente móvil nativo en **Android (Java)** para la demostración funcional de **Trabajo de Título 1 (TT1)** de VeciDatoCL (UTEM), alineado 1:1 con `backend/contracts/api_demo.md` y `backend/app/schemas.py`.

---

## Estructura de paquetes (cero conflictos entre ramas)

```text
android/app/src/main/java/cl/utem/vecidatocl/
├── data/
│   ├── model/         # DTOs congelados (Commit 0) alineados con schemas.py
│   ├── network/       # VeciDatoApi (9 rutas), ApiClient (USE_MOCK + JWT), ApiErrorParser
│   └── session/       # SessionManager (SharedPreferences: JWT, user_id, rol, nombre_visible)
├── util/
│   └── IntentExtras.java   # Contrato de 4 extras Walter -> Ian
├── mock/              # [Carril 2 · Walter] MockApiService (espejo de seed_demo.sql)
└── ui/
    ├── auth/          # [Carril 2 · Walter] LoginActivity (Bloque A1)
    ├── prestadores/   # [Carril 2 · Walter] CatalogoActivity + PerfilPrestadorActivity (A2 y A3)
    └── servicios/     # [Carril 3 · Ian]    CrearServicioActivity + DetalleServicioActivity (C1 y C2)
```

---

## Cómo abrir y ejecutar en Android Studio

1. Abrir la carpeta `android/` en **Android Studio** (requiere JDK 17+ y Android SDK 34).
2. Por defecto el proyecto trae **`BuildConfig.USE_MOCK = true`** en `app/build.gradle`, por lo que el flujo completo **Login → Catálogo con filtros → Perfil → CrearServicioActivity (extras verificados)** funciona de inmediato en el emulador sin levantar el servidor.
3. Cuentas demo cargadas en el Mock (idénticas a `seed_demo.sql`):
   - **Cliente A:** `cliente.a@demo.vecidato.cl` / `DemoVeciDato2026!`
   - **Prestador B:** `prestador.b@demo.vecidato.cl` / `DemoVeciDato2026!`

---

## Conexión a FastAPI real (Merge de integración 14–15 dic.)

1. Levantar FastAPI desde `backend/` en el mismo equipo del emulador:
   ```bash
   uvicorn app.main:app --host 0.0.0.0 --port 8000
   ```
2. En `android/app/build.gradle`, cambiar únicamente:
   ```gradle
   buildConfigField "boolean", "USE_MOCK", "false"
   ```
   (`API_BASE_URL` ya apunta a `http://10.0.2.2:8000/` y `res/xml/network_security_config.xml` ya autoriza tráfico cleartext local para `10.0.2.2`).

---

## Contrato de Intent (Walter → Ian)

Al presionar **«Solicitar servicio»** en `PerfilPrestadorActivity`, se lanza `CrearServicioActivity` con:
- `IntentExtras.EXTRA_PRESTADOR_ID` (`String` UUID)
- `IntentExtras.EXTRA_PRESTADOR_NOMBRE` (`String`)
- `IntentExtras.EXTRA_OFICIO_ID` (`int` — siempre declarado por el prestador, cumple FK `oficio_del_prestador`)
- `IntentExtras.EXTRA_SECTOR_ID` (`int` — sector de cobertura en Puente Alto)
