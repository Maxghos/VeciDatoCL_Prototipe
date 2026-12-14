package cl.utem.vecidatocl.ui.servicios.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.util.List;

import cl.utem.vecidatocl.data.session.SessionManager;

/**
 * Implementación simulada (USE_MOCK = true). Envuelve {@link MockServiciosStore} y agrega
 * una latencia artificial para que los indicadores de carga se vean como con la red real.
 * Lee el actor activo desde {@link SessionManager} (respaldo: Cliente A) para respetar E03
 * incluso al iniciar sesión como Prestador B. Es un singleton: los servicios creados sobreviven
 * mientras la app esté abierta (al cerrar la app se pierden, como cualquier mock).
 */
public class MockServiciosRepo implements ServiciosRepository {

    private static final long LATENCIA_MS = 600;
    private static MockServiciosRepo instancia;

    private final MockServiciosStore store = new MockServiciosStore();
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile Context appContext;

    public static synchronized MockServiciosRepo getInstance() {
        if (instancia == null) instancia = new MockServiciosRepo();
        return instancia;
    }

    private MockServiciosRepo() {
    }

    public void setAppContext(Context context) {
        this.appContext = context == null ? null : context.getApplicationContext();
    }

    private String activeUserId() {
        if (appContext != null) {
            String uid = new SessionManager(appContext).getUserId();
            if (uid != null && !uid.trim().isEmpty()) {
                return uid.trim();
            }
        }
        return DatosDemo.CLIENTE_A_ID;
    }

    /** Operación sobre el store que puede lanzar MockApiException. */
    private interface Operacion<T> {
        T ejecutar();
    }

    private <T> void diferir(Operacion<T> op, ResultCallback<T> cb) {
        main.postDelayed(() -> {
            try {
                cb.onExito(op.ejecutar());
            } catch (MockApiException e) {
                cb.onError(e.error);
            }
        }, LATENCIA_MS);
    }

    @Override
    public void obtenerPrestador(String prestadorId, ResultCallback<PrestadorPublico> cb) {
        diferir(() -> DatosDemo.prestador(prestadorId), cb);
    }

    @Override
    public void listarOficios(ResultCallback<List<ItemCatalogo>> cb) {
        diferir(() -> DatosDemo.OFICIOS, cb);
    }

    @Override
    public void listarSectores(ResultCallback<List<ItemCatalogo>> cb) {
        diferir(() -> DatosDemo.SECTORES, cb);
    }

    @Override
    public void crearServicio(CrearServicioRequest req, String idempotencyKey, ResultCallback<Servicio> cb) {
        diferir(() -> store.crear(activeUserId(), req, idempotencyKey), cb);
    }

    @Override
    public void obtenerServicio(String servicioId, ResultCallback<Servicio> cb) {
        diferir(() -> store.obtener(activeUserId(), servicioId), cb);
    }

    @Override
    public void cancelarServicio(String servicioId, ResultCallback<Servicio> cb) {
        diferir(() -> store.cancelar(activeUserId(), servicioId), cb);
    }

    @Override
    public void listarRecibidas(ResultCallback<List<Servicio>> cb) {
        diferir(() -> store.listarRecibidas(activeUserId()), cb);
    }

    @Override
    public void responder(String servicioId, boolean aceptar, ResultCallback<Servicio> cb) {
        diferir(() -> aceptar
                ? store.aceptar(activeUserId(), servicioId)
                : store.rechazar(activeUserId(), servicioId), cb);
    }

    // ---- Solo para el modo demo: simula lo que en vivo hará Prestador B desde Postman/Swagger ----
    // Actúa como el prestador del propio servicio, así funciona con cualquier id que envíe el Perfil.

    public void simularAceptacionPrestador(String servicioId, ResultCallback<Servicio> cb) {
        diferir(() -> store.aceptar(store.prestadorDe(servicioId), servicioId), cb);
    }

    public void simularRechazoPrestador(String servicioId, ResultCallback<Servicio> cb) {
        diferir(() -> store.rechazar(store.prestadorDe(servicioId), servicioId), cb);
    }
}
