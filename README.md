# VeciDatoCL

**VeciDatoCL** es un prototipo móvil desarrollado como Trabajo de Título de Ingeniería Informática en la **Universidad Tecnológica Metropolitana (UTEM)**, orientado a conectar a habitantes de la comuna de **Puente Alto** con prestadores independientes de cuatro oficios domiciliarios: **carpintería**, **gasfitería sanitaria** (excluyendo instalaciones de gas), **pintura** y **cerrajería**.

---

## ¿De qué trata el proyecto?

En la contratación de oficios domiciliarios a través de redes vecinales o plataformas convencionales existen dos fricciones recurrentes:

1. **Incertidumbre sobre el oficio requerido:** las personas suelen describir síntomas cotidianos en lenguaje coloquial sin saber con certeza qué oficio corresponde contratar.
2. **Falta de evidencia verificable:** las galerías de fotografías o calificaciones abiertas rara vez permiten comprobar si una imagen fue alterada, si corresponde a un servicio efectivamente aceptado por ambas partes o si el cliente pudo revisar y observar el registro.

Para abordar ambos problemas, VeciDatoCL combina dos componentes técnicos desacoplados detrás de una arquitectura de tres capas (**Android nativo en Java** + **API REST en FastAPI** + **Supabase / PostgreSQL 16 con RLS y Storage privado**):

### 1. Portafolio de evidencia trazable
- Un servicio nace a solicitud de un cliente autenticado y debe ser aceptado por un prestador (cuenta distinta) antes de admitir evidencia.
- Las fotografías de *antes* y *después* se recodifican sin metadatos **EXIF/GPS**, reciben huella criptográfica **SHA-256**, manifiesto ordenado y marcas temporales **UTC** asignadas por el servidor.
- Cada carga genera una **versión inmutable**: el cliente revisa (confirma u observa) la versión vigente —el silencio nunca confirma automáticamente— y el prestador puede registrar una réplica sin borrar la observación original. La valoración es opcional y separada de la confirmación técnica.

### 2. Clasificación de solicitudes en CPU
- Clasifica descripciones breves en español chileno dentro de una taxonomía cerrada de **seis categorías**: `carpinteria`, `gasfiteria`, `pintura`, `cerrajeria`, `ambigua_insuficiente` y `fuera_catalogo`.
- Ante menciones de riesgo de gas, dispara una **alerta determinista** con referencia a la **Superintendencia de Electricidad y Combustibles (SEC)** sin emitir instrucciones de reparación.
- Compara de forma controlada tres enfoques livianos en CPU (`TF-IDF + Regresión Logística`, `Qwen2.5-0.5B-Instruct` mediante Ollama y `MiniLM` multilingüe congelado + Regresión Logística), manteniendo la **búsqueda manual** por oficio y sector siempre disponible.

---

## Alcance y privacidad

- **Enfoque acotado:** sin pasarela de pagos, sin chat interno (el contacto se realiza mediante enlace externo a WhatsApp o llamada telefónica), sin geolocalización exacta y exclusivo para **Android nativo (Java)**.
- **Privacidad por diseño:** alineado con los principios de la **Ley N.º 21.719**, separando estrictamente vistas públicas (sin teléfonos ni identidad de clientes) de tablas privadas protegidas por políticas *Row Level Security* (RLS), URLs firmadas temporales y eliminación de metadatos.

---

## Equipo y organización del repositorio

- **Autores:** Walter Olarte, Maximiliano Rubio e Ian Tseng
- **Profesor Guía:** Carlos Muñoz (UTEM)

El desarrollo se organiza de forma modular por ramas independientes antes de su integración en `main`:
- `feat/backend-api` — API REST en FastAPI, esquema SQL y pruebas automatizadas (`pytest`).
- `feat/android-catalogo` — Autenticación, catálogo público y perfil del prestador en Android.
- `feat/android-servicios` — Creación/seguimiento de servicios en Android y kit de demostración.

---

## Estado del proyecto

> 🚧 **Proyecto en proceso (en desarrollo):** VeciDatoCL se encuentra actualmente en fase de construcción e integración progresiva, avanzando desde el diseño y verificación inicial de **Trabajo de Título 1 (TT1)** hacia la demostración funcional del prototipo y su posterior ejecución experimental completa en **Trabajo de Título 2 (TT2)**.
