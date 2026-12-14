package cl.utem.vecidatocl.ui.prestadores;

/** Reglas del formulario de perfil; Java puro para probarlo con JUnit. */
public final class ValidadorPerfil {

    private ValidadorPerfil() {
    }

    /**
     * Devuelve el teléfono como +569XXXXXXXX, "" si quedó vacío (es opcional)
     * o null si no es un celular chileno válido.
     */
    public static String normalizarTelefono(String texto) {
        if (texto == null) return "";
        String t = texto.replaceAll("[\\s()-]", "");
        if (t.isEmpty()) return "";
        if (t.matches("\\+569\\d{8}")) return t;
        if (t.matches("569\\d{8}")) return "+" + t;
        if (t.matches("9\\d{8}")) return "+56" + t;
        return null;
    }
}
