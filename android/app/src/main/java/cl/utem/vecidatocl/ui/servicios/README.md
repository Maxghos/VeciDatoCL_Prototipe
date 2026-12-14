# ui/servicios — Carril 3 (Ian Tseng)

Segunda mitad del flujo Android: **crear solicitud** y **ver su estado**.

```
ui/servicios/
├── CrearServicioActivity      C1 · formulario (EXTRA_PRESTADOR_ID/NOMBRE + EXTRA_OFICIO_ID/SECTOR_ID)
├── CrearServicioViewModel        perfil del prestador → oficios/sectores válidos, Idempotency-Key
├── DetalleServicioActivity    C2 · badge de estado, creado_en / aceptado_en UTC, «Actualizar estado»
├── DetalleServicioViewModel      GET /v1/servicios/{id}, detecta cambio solicitado → aceptado
├── MisServiciosActivity          lista local de solicitudes creadas en este teléfono
├── MisServiciosAdapter
├── DemoServiciosActivity         laboratorio: probar el carril sin Login/Perfil (login de prueba en modo real)
├── EstadoUi · Recurso · Evento   helpers de UI
└── data/
    ├── ServiciosRepository       contrato único para las pantallas
    ├── MockServiciosRepo         USE_MOCK = true  (MockServiciosStore = reglas en memoria)
    ├── ApiServiciosRepo          USE_MOCK = false (Retrofit + JWT + manejo de errores)
    ├── ServiciosRepoProvider     elige mock o real según BuildConfig
    ├── ServiciosApi              rutas Retrofit del contrato
    ├── Servicio · CrearServicioRequest · ItemCatalogo · PrestadorPublico · EstadoServicio   DTOs del contrato
    ├── ApiError · ApiErrorParser errores HTTP → mensajes en español
    ├── ValidadorSolicitud        reglas del formulario (3–500 caracteres)
    ├── SesionServicios · JwtUtil lectura del token de la sesión
    ├── FormatoFecha              UTC del servidor + hora de Chile
    ├── ServiciosLocales          ids guardados para «Mis servicios»
    └── DatosDemo                 copia de seed_demo.sql: 4 oficios, 12 sectores, Prestador B
```

Pruebas unitarias (JVM, sin emulador): `./gradlew testDebugUnitTest` → 41 pruebas en `app/src/test/.../ui/servicios/data/`,
incluida `ContratoJsonTest`, que lee JSON copiado del backend real (`backend/contracts/api_demo.md`).

Contrato: ver `docs/ENSAMBLE.md` §5 (verificado contra `feat/backend-api`). «Cancelar» está apagado porque la API de la
demo no tiene `/cancelar` (`ServiciosRepoProvider.CANCELAR_HABILITADO`).
