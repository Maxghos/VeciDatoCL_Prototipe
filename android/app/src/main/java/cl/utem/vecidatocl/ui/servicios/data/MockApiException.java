package cl.utem.vecidatocl.ui.servicios.data;

/** Error que lanza el almacén simulado; el repo lo traduce a onError(ApiError). */
public class MockApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public final transient ApiError error;

    public MockApiException(int status, String codigo, String mensaje) {
        super(mensaje);
        this.error = new ApiError(status, codigo, mensaje);
    }
}
