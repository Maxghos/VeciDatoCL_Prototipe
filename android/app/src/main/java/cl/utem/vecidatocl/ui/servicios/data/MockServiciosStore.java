package cl.utem.vecidatocl.ui.servicios.data;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * "Backend de bolsillo" en memoria que imita las reglas de la API real
 * (backend/app/routers/servicios.py + funciones de schema.sql):
 *  - 401 NO_AUTENTICADO si no hay actor (sin token).
 *  - 422 VALIDACION si los datos no cumplen el formulario o el prestador no declara el oficio.
 *  - 409 PARTES_IGUALES si el cliente se solicita a sí mismo (E03).
 *  - 403 PROHIBIDO si un tercero lee o modifica un servicio ajeno (E06).
 *  - 409 CONFLICTO_ESTADO si se intenta una transición desde un estado que no es "solicitado".
 *  - Idempotency-Key: repetir la clave con el mismo cuerpo devuelve el mismo servicio;
 *    con un cuerpo distinto responde 409 CONFLICTO_ESTADO (igual que el backend).
 *
 * Es Java puro (sin Android) para poder probarlo con JUnit en el PC.
 */
public class MockServiciosStore {

    private final Clock reloj;
    private final Map<String, Servicio> servicios = new LinkedHashMap<>();
    /** clave de idempotencia -> {huella del cuerpo, id del servicio} */
    private final Map<String, String[]> idempotencia = new HashMap<>();

    public MockServiciosStore() {
        this(Clock.systemUTC());
    }

    /** Constructor para pruebas: permite fijar la hora. */
    public MockServiciosStore(Clock reloj) {
        this.reloj = reloj;
    }

    public synchronized Servicio crear(String actorId, CrearServicioRequest req, String idempotencyKey) {
        exigirActor(actorId);
        String descripcion = ValidadorSolicitud.normalizar(req.descripcion);
        String huella = req.prestadorId + "|" + req.oficioId + "|" + req.sectorId + "|" + descripcion;
        String clave = idempotencyKey == null ? null : actorId + "|" + idempotencyKey;
        if (clave != null && idempotencia.containsKey(clave)) {
            String[] previo = idempotencia.get(clave);
            if (!previo[0].equals(huella)) {
                throw new MockApiException(409, ApiError.CONFLICTO_ESTADO,
                        "La clave Idempotency-Key ya fue usada con un cuerpo de solicitud distinto.");
            }
            return servicios.get(previo[1]).copia();
        }

        String oficioId = req.oficioId == null ? null : String.valueOf(req.oficioId);
        String sectorId = req.sectorId == null ? null : String.valueOf(req.sectorId);
        ValidadorSolicitud.Resultado v = ValidadorSolicitud.validar(req.prestadorId, oficioId, sectorId, descripcion);
        if (!v.esValido()) {
            throw new MockApiException(422, ApiError.VALIDACION, v.primerError());
        }
        String oficio = DatosDemo.nombreDe(DatosDemo.OFICIOS, oficioId);
        String sector = DatosDemo.nombreDe(DatosDemo.SECTORES, sectorId);
        if (oficio == null || sector == null) {
            throw new MockApiException(422, ApiError.VALIDACION, "Parámetros o referencias inválidas.");
        }
        if (actorId.equalsIgnoreCase(req.prestadorId)) {
            throw new MockApiException(409, ApiError.PARTES_IGUALES,
                    "El cliente y el prestador deben ser cuentas distintas.");
        }
        PrestadorPublico prestador = DatosDemo.prestador(req.prestadorId);
        if (!prestador.declaraOficio(oficioId)) {
            throw new MockApiException(422, ApiError.VALIDACION,
                    "El prestador seleccionado no declara el oficio solicitado.");
        }

        Servicio s = new Servicio();
        s.id = UUID.randomUUID().toString();
        s.estado = EstadoServicio.SOLICITADO.valorApi;
        s.estadoEvidencia = "sin_evidencia";
        s.clienteId = actorId; // E02: el actor sale de la sesión, nunca del cuerpo.
        s.prestadorId = req.prestadorId;
        s.prestadorNombre = prestador.nombreVisible;
        s.oficioId = oficioId;
        s.oficioNombre = oficio;
        s.sectorId = sectorId;
        s.sectorNombre = sector;
        s.descripcion = descripcion;
        s.creadoEn = ahoraUtc();
        s.aceptadoEn = null;

        servicios.put(s.id, s);
        if (clave != null) idempotencia.put(clave, new String[]{huella, s.id});
        return s.copia();
    }

    public synchronized Servicio obtener(String actorId, String servicioId) {
        exigirActor(actorId);
        Servicio s = buscar(servicioId);
        if (!actorId.equalsIgnoreCase(s.clienteId) && !actorId.equalsIgnoreCase(s.prestadorId)) {
            throw prohibido();
        }
        return s.copia();
    }

    /** Solicitudes dirigidas a este prestador, más recientes primero. */
    public synchronized List<Servicio> listarRecibidas(String actorId) {
        exigirActor(actorId);
        List<Servicio> recibidas = new ArrayList<>();
        for (Servicio s : servicios.values()) {
            if (actorId.equalsIgnoreCase(s.prestadorId)) recibidas.add(0, s.copia());
        }
        return recibidas.size() > 20 ? new ArrayList<>(recibidas.subList(0, 20)) : recibidas;
    }

    public synchronized Servicio aceptar(String actorId, String servicioId) {
        return transicionPrestador(actorId, servicioId, EstadoServicio.ACEPTADO);
    }

    public synchronized Servicio rechazar(String actorId, String servicioId) {
        return transicionPrestador(actorId, servicioId, EstadoServicio.RECHAZADO);
    }

    /** No existe aún en la API real (ver ServiciosRepoProvider.CANCELAR_HABILITADO). */
    public synchronized Servicio cancelar(String actorId, String servicioId) {
        exigirActor(actorId);
        Servicio s = buscar(servicioId);
        if (!actorId.equalsIgnoreCase(s.clienteId)) throw prohibido();
        return cambiarEstado(s, EstadoServicio.CANCELADO);
    }

    /** Prestador del servicio (para simular su aceptación en modo demo, sea cual sea su id). */
    public synchronized String prestadorDe(String servicioId) {
        return buscar(servicioId).prestadorId;
    }

    public synchronized int cantidad() {
        return servicios.size();
    }

    // ----------------------------------------------------------------------------------------

    private Servicio transicionPrestador(String actorId, String servicioId, EstadoServicio destino) {
        exigirActor(actorId);
        Servicio s = buscar(servicioId);
        if (!actorId.equalsIgnoreCase(s.prestadorId)) throw prohibido();
        return cambiarEstado(s, destino);
    }

    private Servicio cambiarEstado(Servicio s, EstadoServicio destino) {
        if (s.getEstado() != EstadoServicio.SOLICITADO) {
            throw new MockApiException(409, ApiError.CONFLICTO_ESTADO,
                    "Transición u operación no permitida en el estado actual del recurso.");
        }
        s.estado = destino.valorApi;
        if (destino == EstadoServicio.ACEPTADO) s.aceptadoEn = ahoraUtc();
        return s.copia();
    }

    private Servicio buscar(String servicioId) {
        Servicio s = servicioId == null ? null : servicios.get(servicioId);
        if (s == null) {
            throw new MockApiException(404, ApiError.NO_ENCONTRADO, "Servicio no encontrado.");
        }
        return s;
    }

    private static void exigirActor(String actorId) {
        if (actorId == null || actorId.isEmpty()) {
            throw new MockApiException(401, ApiError.NO_AUTENTICADO, "Falta el token de autenticación Bearer.");
        }
    }

    private static MockApiException prohibido() {
        return new MockApiException(403, ApiError.PROHIBIDO,
                "No tienes autorización para ver el detalle privado de este servicio.");
    }

    /** Igual que el servidor: hora UTC en ISO-8601 (ej. 2026-12-14T15:04:05Z). */
    private String ahoraUtc() {
        return Instant.now(reloj).truncatedTo(ChronoUnit.SECONDS).toString();
    }
}
