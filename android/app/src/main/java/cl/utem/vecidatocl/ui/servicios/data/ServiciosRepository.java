package cl.utem.vecidatocl.ui.servicios.data;

import java.util.List;

/**
 * Contrato único que usan las pantallas de ui/servicios/.
 * Dos implementaciones: {@link MockServiciosRepo} (USE_MOCK = true) y {@link ApiServiciosRepo} (API real).
 * Las Activities nunca saben cuál de las dos están usando.
 */
public interface ServiciosRepository {

    /** GET /v1/prestadores/{id}: oficios declarados y sectores de cobertura del prestador. */
    void obtenerPrestador(String prestadorId, ResultCallback<PrestadorPublico> cb);

    void listarOficios(ResultCallback<List<ItemCatalogo>> cb);

    void listarSectores(ResultCallback<List<ItemCatalogo>> cb);

    /**
     * POST /v1/servicios.
     * @param idempotencyKey UUID generado una vez por intento de envío: si el usuario reintenta
     *                       tras un corte de red, el backend no crea un servicio duplicado.
     */
    void crearServicio(CrearServicioRequest req, String idempotencyKey, ResultCallback<Servicio> cb);

    /** GET /v1/servicios/{id}. */
    void obtenerServicio(String servicioId, ResultCallback<Servicio> cb);

    /**
     * POST /v1/servicios/{id}/cancelar (solo el cliente, solo si está "solicitado").
     * La API de la demo TT1 todavía NO tiene esta ruta: la UI solo la ofrece si
     * ServiciosRepoProvider.CANCELAR_HABILITADO es true.
     */
    void cancelarServicio(String servicioId, ResultCallback<Servicio> cb);

    /** GET /v1/servicios: solicitudes recibidas por el prestador, más recientes primero (máx. 20). */
    default void listarRecibidas(ResultCallback<List<Servicio>> cb) {
        cb.onError(new ApiError(501, ApiError.DESCONOCIDO, "No disponible"));
    }

    /** POST /v1/servicios/{id}/aceptar o /rechazar (solo el prestador asociado). */
    default void responder(String servicioId, boolean aceptar, ResultCallback<Servicio> cb) {
        cb.onError(new ApiError(501, ApiError.DESCONOCIDO, "No disponible"));
    }
}
