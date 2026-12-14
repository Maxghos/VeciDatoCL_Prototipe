package cl.utem.vecidatocl.ui.servicios.data;

/** Resultado asíncrono de una operación del repositorio. Siempre se invoca en el hilo principal. */
public interface ResultCallback<T> {
    void onExito(T resultado);

    void onError(ApiError error);
}
