package cl.utem.vecidatocl.ui.servicios;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.Locale;

import cl.utem.vecidatocl.ui.servicios.data.ApiError;
import cl.utem.vecidatocl.ui.servicios.data.EstadoServicio;
import cl.utem.vecidatocl.ui.servicios.data.MockServiciosRepo;
import cl.utem.vecidatocl.ui.servicios.data.ResultCallback;
import cl.utem.vecidatocl.ui.servicios.data.Servicio;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosLocales;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosRepoProvider;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosRepository;

/**
 * C2 · Estado del servicio: GET /v1/servicios/{id} al abrir y con «Actualizar estado»,
 * cancelación opcional y (solo en mock) simulación de la respuesta del prestador.
 */
public class DetalleServicioViewModel extends AndroidViewModel {

    private final ServiciosRepository repo;
    private final MutableLiveData<Recurso<Servicio>> servicio = new MutableLiveData<>();
    private final MutableLiveData<Boolean> accionEnCurso = new MutableLiveData<>(false);
    private final MutableLiveData<Evento<String>> mensajes = new MutableLiveData<>();
    private final MutableLiveData<Evento<ApiError>> errores = new MutableLiveData<>();

    private String servicioId;
    private String prestadorNombreRespaldo;
    /** Último servicio mostrado: se mantiene en pantalla aunque un refresco falle. */
    private Servicio ultimo;
    private long ultimaConsultaMs;

    public DetalleServicioViewModel(@NonNull Application app) {
        super(app);
        repo = ServiciosRepoProvider.get(app);
    }

    /** Se llama en onCreate; solo carga la primera vez (no al rotar). */
    public void iniciar(String servicioId, String prestadorNombreRespaldo) {
        if (this.servicioId != null) return;
        this.servicioId = servicioId;
        this.prestadorNombreRespaldo = prestadorNombreRespaldo;
        actualizar();
    }

    public LiveData<Recurso<Servicio>> getServicio() {
        return servicio;
    }

    public LiveData<Boolean> getAccionEnCurso() {
        return accionEnCurso;
    }

    public LiveData<Evento<String>> getMensajes() {
        return mensajes;
    }

    public LiveData<Evento<ApiError>> getErrores() {
        return errores;
    }

    public Servicio getUltimo() {
        return ultimo;
    }

    public long getUltimaConsultaMs() {
        return ultimaConsultaMs;
    }

    /** «Actualizar estado»: GET /v1/servicios/{id}. */
    public void actualizar() {
        if (Boolean.TRUE.equals(accionEnCurso.getValue())) return;
        accionEnCurso.setValue(true);
        if (ultimo == null) servicio.setValue(Recurso.cargando());
        repo.obtenerServicio(servicioId, new ResultCallback<Servicio>() {
            @Override
            public void onExito(Servicio s) {
                publicar(s, true);
            }

            @Override
            public void onError(ApiError error) {
                accionEnCurso.setValue(false);
                if (esNoAutenticado(error)) {
                    errores.setValue(new Evento<>(error));
                    return;
                }
                if (ultimo == null) {
                    servicio.setValue(Recurso.error(error)); // pantalla de error completa
                } else {
                    mensajes.setValue(new Evento<>(error.mensajeUsuario())); // conserva lo ya mostrado
                }
            }
        });
    }

    public void cancelar() {
        ejecutarAccion(cb -> repo.cancelarServicio(servicioId, cb), "Solicitud cancelada.");
    }

    // ---- Solo USE_MOCK = true ----

    public void simularAceptacion() {
        ejecutarAccion(cb -> MockServiciosRepo.getInstance().simularAceptacionPrestador(servicioId, cb),
                "Simulado: el prestador aceptó. (En vivo esto lo hace Prestador B desde Postman.)");
    }

    public void simularRechazo() {
        ejecutarAccion(cb -> MockServiciosRepo.getInstance().simularRechazoPrestador(servicioId, cb),
                "Simulado: el prestador rechazó la solicitud.");
    }

    // ----------------------------------------------------------------------------------------

    private interface Accion {
        void ejecutar(ResultCallback<Servicio> cb);
    }

    private void ejecutarAccion(Accion accion, String mensajeExito) {
        if (Boolean.TRUE.equals(accionEnCurso.getValue())) return;
        accionEnCurso.setValue(true);
        accion.ejecutar(new ResultCallback<Servicio>() {
            @Override
            public void onExito(Servicio s) {
                publicar(s, false);
                mensajes.setValue(new Evento<>(mensajeExito));
            }

            @Override
            public void onError(ApiError error) {
                accionEnCurso.setValue(false);
                if (esNoAutenticado(error)) {
                    errores.setValue(new Evento<>(error));
                    return;
                }
                mensajes.setValue(new Evento<>(error.mensajeUsuario()));
            }
        });
    }

    private static boolean esNoAutenticado(ApiError error) {
        return error != null && (error.status == 401 || ApiError.NO_AUTENTICADO.equals(error.codigo));
    }

    private void publicar(Servicio s, boolean avisarCambio) {
        EstadoServicio antes = ultimo != null ? ultimo.getEstado() : null;
        if (s.prestadorNombre == null) {
            String local = ServiciosLocales.nombrePrestador(getApplication(), s.id);
            s.prestadorNombre = local != null ? local : prestadorNombreRespaldo;
        }
        ultimo = s;
        ultimaConsultaMs = System.currentTimeMillis();
        ServiciosLocales.guardar(getApplication(), s, prestadorNombreRespaldo);
        accionEnCurso.setValue(false);
        servicio.setValue(Recurso.exito(s));

        if (avisarCambio && antes != null && antes != s.getEstado()) {
            mensajes.setValue(new Evento<>("El estado cambió: " + antes.etiqueta + " → " + s.getEstado().etiqueta));
        } else if (avisarCambio && antes != null) {
            mensajes.setValue(new Evento<>("Sin cambios: sigue " + s.getEstado().etiqueta.toLowerCase(Locale.ROOT)));
        }
    }
}
