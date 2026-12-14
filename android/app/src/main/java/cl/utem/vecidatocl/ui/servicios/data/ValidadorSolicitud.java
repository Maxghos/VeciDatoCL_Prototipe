package cl.utem.vecidatocl.ui.servicios.data;

/**
 * Reglas del formulario "Crear solicitud" (Acotación Figma: oficio, sector y descripción 3–500 car.).
 * Clase Java pura: la usan la pantalla (validación inmediata) y el mock (mismo criterio que el backend).
 */
public final class ValidadorSolicitud {

    public static final int DESCRIPCION_MIN = 3;
    public static final int DESCRIPCION_MAX = 500;

    private ValidadorSolicitud() {
    }

    /** Resultado con un mensaje por campo; null en un campo = campo válido. */
    public static final class Resultado {
        public String errorPrestador;
        public String errorOficio;
        public String errorSector;
        public String errorDescripcion;

        public boolean esValido() {
            return errorPrestador == null && errorOficio == null
                    && errorSector == null && errorDescripcion == null;
        }

        /** Primer error encontrado, para mostrar un único mensaje (p. ej. en el mock). */
        public String primerError() {
            if (errorPrestador != null) return errorPrestador;
            if (errorOficio != null) return errorOficio;
            if (errorSector != null) return errorSector;
            return errorDescripcion;
        }
    }

    public static Resultado validar(String prestadorId, String oficioId, String sectorId, String descripcion) {
        Resultado r = new Resultado();
        if (estaVacio(prestadorId)) {
            r.errorPrestador = "Falta el prestador. Vuelve al perfil e inténtalo de nuevo.";
        }
        if (aEntero(oficioId) == null) {
            r.errorOficio = "Selecciona un oficio.";
        }
        if (aEntero(sectorId) == null) {
            r.errorSector = "Selecciona un sector.";
        }
        r.errorDescripcion = validarDescripcion(descripcion);
        return r;
    }

    public static String validarDescripcion(String descripcion) {
        int largo = normalizar(descripcion).length();
        if (largo < DESCRIPCION_MIN) {
            return "Describe el trabajo con al menos " + DESCRIPCION_MIN + " caracteres.";
        }
        if (largo > DESCRIPCION_MAX) {
            return "La descripción no puede superar " + DESCRIPCION_MAX + " caracteres.";
        }
        return null;
    }

    /** Quita espacios al inicio/fin: "   " no cuenta como descripción válida. */
    public static String normalizar(String texto) {
        return texto == null ? "" : texto.trim();
    }

    /** Los ids de oficio y sector son enteros positivos en la API; null si el texto no lo es. */
    public static Integer aEntero(String s) {
        if (s == null) return null;
        try {
            int v = Integer.parseInt(s.trim());
            return v >= 1 ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean estaVacio(String s) {
        return s == null || s.trim().isEmpty();
    }
}
