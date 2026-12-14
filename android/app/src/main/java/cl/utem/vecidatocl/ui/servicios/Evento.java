package cl.utem.vecidatocl.ui.servicios;

/**
 * Envoltorio para mensajes de una sola vez (Snackbar/Toast) en LiveData:
 * evita que el mensaje se repita al rotar la pantalla.
 */
public final class Evento<T> {

    private final T contenido;
    private boolean consumido = false;

    public Evento(T contenido) {
        this.contenido = contenido;
    }

    /** Devuelve el contenido la primera vez y null las siguientes. */
    public T consumir() {
        if (consumido) return null;
        consumido = true;
        return contenido;
    }
}
