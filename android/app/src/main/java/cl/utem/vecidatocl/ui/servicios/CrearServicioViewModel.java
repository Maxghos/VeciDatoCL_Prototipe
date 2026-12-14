package cl.utem.vecidatocl.ui.servicios;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import cl.utem.vecidatocl.ui.servicios.data.ApiError;
import cl.utem.vecidatocl.ui.servicios.data.CrearServicioRequest;
import cl.utem.vecidatocl.ui.servicios.data.ItemCatalogo;
import cl.utem.vecidatocl.ui.servicios.data.PrestadorPublico;
import cl.utem.vecidatocl.ui.servicios.data.ResultCallback;
import cl.utem.vecidatocl.ui.servicios.data.Servicio;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosRepoProvider;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosRepository;
import cl.utem.vecidatocl.ui.servicios.data.ValidadorSolicitud;

/**
 * Lógica de la pantalla "Crear solicitud". Sobrevive a la rotación, así que los datos
 * no se vuelven a pedir y un envío en curso no se pierde ni se duplica.
 *
 * Carga el perfil público del prestador (GET /v1/prestadores/{id}) para ofrecer solo
 * los oficios que declara y los sectores que cubre. Si el perfil no trae alguna de esas
 * listas, usa el catálogo completo (GET /v1/oficios o /v1/sectores).
 */
public class CrearServicioViewModel extends AndroidViewModel {

    /** Opciones de los dos desplegables, ya resueltas. */
    public static final class Opciones {
        public final String nombrePrestador;
        public final List<ItemCatalogo> oficios;
        public final List<ItemCatalogo> sectores;

        Opciones(String nombrePrestador, List<ItemCatalogo> oficios, List<ItemCatalogo> sectores) {
            this.nombrePrestador = nombrePrestador;
            this.oficios = oficios;
            this.sectores = sectores;
        }
    }

    private final ServiciosRepository repo;

    private final MutableLiveData<Recurso<Opciones>> opciones = new MutableLiveData<>();
    private final MutableLiveData<Recurso<Servicio>> envio = new MutableLiveData<>();
    private final MutableLiveData<ValidadorSolicitud.Resultado> validacion = new MutableLiveData<>();

    /** Selecciones actuales (el texto del desplegable se restaura solo; el objeto no). */
    ItemCatalogo oficioSeleccionado;
    ItemCatalogo sectorSeleccionado;

    private String prestadorId;
    private String oficioPreferido;
    private String sectorPreferido;

    /**
     * Misma clave mientras se reintenta un envío que pudo llegar al servidor (corte de red o 5xx):
     * así el backend no crea dos servicios. Se renueva tras un error definitivo (4xx) o al cambiar
     * los datos respecto de {@link #idempotencySignature}.
     */
    private String idempotencyKey;
    private String idempotencySignature;

    public CrearServicioViewModel(@NonNull Application app) {
        super(app);
        repo = ServiciosRepoProvider.get(app);
    }

    /** Se llama en onCreate; solo carga la primera vez (no al rotar). */
    public void iniciar(String prestadorId, String oficioPreferido, String sectorPreferido) {
        if (this.prestadorId != null) return;
        this.prestadorId = prestadorId;
        this.oficioPreferido = oficioPreferido;
        this.sectorPreferido = sectorPreferido;
        cargarOpciones();
    }

    public LiveData<Recurso<Opciones>> getOpciones() {
        return opciones;
    }

    public LiveData<Recurso<Servicio>> getEnvio() {
        return envio;
    }

    public LiveData<ValidadorSolicitud.Resultado> getValidacion() {
        return validacion;
    }

    String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void cargarOpciones() {
        Recurso<Opciones> actual = opciones.getValue();
        if (actual != null && actual.tipo != Recurso.Tipo.ERROR) return; // ya cargado o cargando
        opciones.setValue(Recurso.cargando());
        repo.obtenerPrestador(prestadorId, new ResultCallback<PrestadorPublico>() {
            @Override
            public void onExito(PrestadorPublico p) {
                completarOficios(p);
            }

            @Override
            public void onError(ApiError error) {
                opciones.setValue(Recurso.error(error));
            }
        });
    }

    private void completarOficios(PrestadorPublico p) {
        if (p.oficios != null && !p.oficios.isEmpty()) {
            completarSectores(p, p.oficios);
            return;
        }
        repo.listarOficios(new ResultCallback<List<ItemCatalogo>>() {
            @Override
            public void onExito(List<ItemCatalogo> todos) {
                completarSectores(p, todos);
            }

            @Override
            public void onError(ApiError error) {
                opciones.setValue(Recurso.error(error));
            }
        });
    }

    private void completarSectores(PrestadorPublico p, List<ItemCatalogo> oficios) {
        if (p.sectores != null && !p.sectores.isEmpty()) {
            publicarOpciones(p, oficios, p.sectores);
            return;
        }
        repo.listarSectores(new ResultCallback<List<ItemCatalogo>>() {
            @Override
            public void onExito(List<ItemCatalogo> todos) {
                publicarOpciones(p, oficios, todos);
            }

            @Override
            public void onError(ApiError error) {
                opciones.setValue(Recurso.error(error));
            }
        });
    }

    private void publicarOpciones(PrestadorPublico p, List<ItemCatalogo> oficios, List<ItemCatalogo> sectores) {
        // Preselección: lo que eligió el usuario en el filtro (extras) o la única opción posible.
        if (oficioSeleccionado == null) oficioSeleccionado = elegir(oficios, oficioPreferido);
        if (sectorSeleccionado == null) sectorSeleccionado = elegir(sectores, sectorPreferido);
        opciones.setValue(Recurso.exito(new Opciones(p.nombreVisible, oficios, sectores)));
    }

    private static ItemCatalogo elegir(List<ItemCatalogo> lista, String preferido) {
        if (lista == null || lista.isEmpty()) return null;
        if (preferido != null) {
            for (ItemCatalogo i : lista) {
                if (i != null && Objects.equals(i.id, preferido)) return i;
            }
        }
        return lista.size() == 1 ? lista.get(0) : null;
    }

    static String firmaIdempotencia(String oficioId, String sectorId, String descripcion) {
        return (oficioId == null ? "" : oficioId)
                + "|" + (sectorId == null ? "" : sectorId)
                + "|" + ValidadorSolicitud.normalizar(descripcion);
    }

    /** Valida y, si todo está bien, envía POST /v1/servicios. */
    public void enviar(String descripcion) {
        Recurso<Servicio> actual = envio.getValue();
        if (actual != null && actual.tipo == Recurso.Tipo.CARGANDO) return; // evita doble toque

        String oficioId = oficioSeleccionado != null ? oficioSeleccionado.id : null;
        String sectorId = sectorSeleccionado != null ? sectorSeleccionado.id : null;
        ValidadorSolicitud.Resultado v = ValidadorSolicitud.validar(prestadorId, oficioId, sectorId, descripcion);
        validacion.setValue(v);
        if (!v.esValido()) return;

        String signature = firmaIdempotencia(oficioId, sectorId, descripcion);
        if (idempotencyKey == null || !Objects.equals(signature, idempotencySignature)) {
            idempotencyKey = UUID.randomUUID().toString();
            idempotencySignature = signature;
        }
        CrearServicioRequest req = new CrearServicioRequest(prestadorId,
                ValidadorSolicitud.aEntero(oficioId), ValidadorSolicitud.aEntero(sectorId),
                ValidadorSolicitud.normalizar(descripcion));

        envio.setValue(Recurso.cargando());
        repo.crearServicio(req, idempotencyKey, new ResultCallback<Servicio>() {
            @Override
            public void onExito(Servicio servicio) {
                idempotencyKey = null;
                idempotencySignature = null;
                envio.setValue(Recurso.exito(servicio));
            }

            @Override
            public void onError(ApiError error) {
                boolean pudoLlegar = error.status == ApiError.SIN_RED || error.status >= 500;
                if (!pudoLlegar) {
                    idempotencyKey = null;
                    idempotencySignature = null;
                }
                envio.setValue(Recurso.error(error));
            }
        });
    }

    /**
     * Si el usuario cambia oficio/sector/descripción tras un error de red, el cuerpo ya no es
     * el mismo: con la clave anterior el backend respondería 409. Se descarta solo si la firma
     * actual difiere de la firma del intento preservado (evita perder la clave al rotar).
     */
    void datosCambiaron(String oficioId, String sectorId, String descripcion) {
        Recurso<Servicio> actual = envio.getValue();
        if (actual != null && actual.tipo == Recurso.Tipo.CARGANDO) return;
        if (idempotencyKey != null) {
            String firmaActual = firmaIdempotencia(oficioId, sectorId, descripcion);
            if (!Objects.equals(firmaActual, idempotencySignature)) {
                idempotencyKey = null;
                idempotencySignature = null;
            }
        }
    }
}
