package cl.utem.vecidatocl.ui.servicios.data;

import java.util.Locale;

/**
 * Estados del ciclo de vida de un servicio (Tabla B2 del informe).
 *
 * Transiciones válidas en la demo:
 *   SOLICITADO -> ACEPTADO   (lo hace el prestador)
 *   SOLICITADO -> RECHAZADO  (lo hace el prestador)
 *   SOLICITADO -> CANCELADO  (lo hace el cliente)
 * Cualquier otra transición la API la responde con 409.
 */
public enum EstadoServicio {
    SOLICITADO("solicitado", "Solicitado"),
    ACEPTADO("aceptado", "Aceptado"),
    RECHAZADO("rechazado", "Rechazado"),
    CANCELADO("cancelado", "Cancelado"),
    /** Estado que la app no conoce (p. ej. uno de TT2): se muestra tal cual, sin romper la pantalla. */
    DESCONOCIDO("desconocido", "Desconocido");

    /** Valor exacto en el JSON de la API. */
    public final String valorApi;
    /** Texto para mostrar en el badge. */
    public final String etiqueta;

    EstadoServicio(String valorApi, String etiqueta) {
        this.valorApi = valorApi;
        this.etiqueta = etiqueta;
    }

    /** Convierte el string de la API (sin importar mayúsculas/espacios) al enum. Nunca devuelve null. */
    public static EstadoServicio desdeApi(String valor) {
        if (valor == null) return DESCONOCIDO;
        String limpio = valor.trim().toLowerCase(Locale.ROOT);
        for (EstadoServicio e : values()) {
            if (e.valorApi.equals(limpio)) return e;
        }
        return DESCONOCIDO;
    }

    /** true si el servicio ya no puede cambiar (estado terminal en la demo). */
    public boolean esFinal() {
        return this == ACEPTADO || this == RECHAZADO || this == CANCELADO;
    }

    /** El cliente solo puede cancelar mientras el servicio sigue "solicitado". */
    public boolean permiteCancelar() {
        return this == SOLICITADO;
    }
}
