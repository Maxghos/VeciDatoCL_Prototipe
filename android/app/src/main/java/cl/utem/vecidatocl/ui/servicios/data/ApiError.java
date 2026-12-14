package cl.utem.vecidatocl.ui.servicios.data;

import cl.utem.vecidatocl.BuildConfig;

/**
 * Error normalizado que llega a la UI, venga de la API real, del mock o de la red.
 * status = código HTTP (0 si no hubo respuesta), codigo = código de negocio (p. ej. PARTES_IGUALES).
 */
public class ApiError {

    public static final int SIN_RED = 0;

    // Códigos de negocio del catálogo de errores (contrato con el backend).
    public static final String NO_AUTENTICADO = "NO_AUTENTICADO";
    public static final String PROHIBIDO = "PROHIBIDO";
    public static final String NO_ENCONTRADO = "NO_ENCONTRADO";
    public static final String PARTES_IGUALES = "PARTES_IGUALES";
    public static final String CONFLICTO_ESTADO = "CONFLICTO_ESTADO";
    public static final String VALIDACION = "VALIDACION";
    public static final String RED = "RED";
    public static final String DESCONOCIDO = "DESCONOCIDO";

    public final int status;
    public final String codigo;
    /** Mensaje técnico (del servidor o de la excepción); útil para el log, no siempre para el usuario. */
    public final String detalle;

    public ApiError(int status, String codigo, String detalle) {
        this.status = status;
        this.codigo = codigo != null ? codigo : DESCONOCIDO;
        this.detalle = detalle;
    }

    /**
     * Mensaje en español para el usuario final. Para 409 y 422 se usa el "mensaje" del backend
     * (ya viene en español y explica la causa exacta, p. ej. "El prestador seleccionado no
     * declara el oficio solicitado."); para el resto, un texto fijo según el status.
     */
    public String mensajeUsuario() {
        if (PARTES_IGUALES.equals(codigo)) {
            return "No puedes solicitarte un servicio a ti mismo.";
        }
        boolean hayDetalle = detalle != null && !detalle.trim().isEmpty();
        switch (status) {
            case SIN_RED:
                return "No hay conexión con el servidor. Revisa que la API esté disponible en "
                        + BuildConfig.API_BASE_URL + ".";
            case 401:
                return "Tu sesión expiró o no es válida. Vuelve a iniciar sesión.";
            case 403:
                return hayDetalle ? detalle : "No tienes permiso para realizar esta acción.";
            case 404:
                // El backend explica qué no existe ("Prestador no encontrado o no publicado.");
                // "Not Found" es la respuesta genérica de una ruta inexistente.
                return hayDetalle && !"Not Found".equalsIgnoreCase(detalle.trim()) ? detalle
                        : "El recurso no existe o ya no está disponible.";
            case 409:
                return hayDetalle ? detalle
                        : "El servicio cambió de estado y la acción ya no es posible. Actualiza para ver su estado.";
            case 422:
                return hayDetalle ? "Datos inválidos: " + detalle : "Hay datos inválidos en la solicitud.";
            default:
                if (status >= 500) return "El servidor tuvo un problema. Intenta nuevamente en unos segundos.";
                return "Ocurrió un error inesperado (" + status + ").";
        }
    }

    @Override
    public String toString() {
        return "ApiError{" + status + ", " + codigo + ", " + detalle + "}";
    }
}
