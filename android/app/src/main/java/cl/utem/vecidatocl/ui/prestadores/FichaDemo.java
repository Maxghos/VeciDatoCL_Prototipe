package cl.utem.vecidatocl.ui.prestadores;

/**
 * Datos ficticios del prestador de demostración (foto, experiencia, reseñas y trabajos).
 * La API todavía no entrega estos campos: borrar esta clase cuando lo haga.
 */
final class FichaDemo {
    private static final String PRESTADOR_ID = "22222222-2222-4222-8222-222222222222";
    static final int REGISTRADOS = 86;
    static final int CONFIRMADOS = 48;

    static boolean aplica(String id) {
        return PRESTADOR_ID.equalsIgnoreCase(id);
    }

    private FichaDemo() {
    }
}
