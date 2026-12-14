package cl.utem.vecidatocl.ui.servicios;

import cl.utem.vecidatocl.ui.servicios.data.ApiError;

/** Estado de una carga para la UI: CARGANDO, EXITO (con datos) o ERROR (con ApiError). */
public final class Recurso<T> {

    public enum Tipo { CARGANDO, EXITO, ERROR }

    public final Tipo tipo;
    public final T datos;
    public final ApiError error;

    private Recurso(Tipo tipo, T datos, ApiError error) {
        this.tipo = tipo;
        this.datos = datos;
        this.error = error;
    }

    public static <T> Recurso<T> cargando() {
        return new Recurso<>(Tipo.CARGANDO, null, null);
    }

    public static <T> Recurso<T> exito(T datos) {
        return new Recurso<>(Tipo.EXITO, datos, null);
    }

    public static <T> Recurso<T> error(ApiError error) {
        return new Recurso<>(Tipo.ERROR, null, error);
    }
}
