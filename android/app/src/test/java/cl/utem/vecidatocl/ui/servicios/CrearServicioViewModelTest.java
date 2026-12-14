package cl.utem.vecidatocl.ui.servicios;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import android.app.Application;

import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import cl.utem.vecidatocl.ui.servicios.data.ApiError;
import cl.utem.vecidatocl.ui.servicios.data.CrearServicioRequest;
import cl.utem.vecidatocl.ui.servicios.data.DatosDemo;
import cl.utem.vecidatocl.ui.servicios.data.ItemCatalogo;
import cl.utem.vecidatocl.ui.servicios.data.PrestadorPublico;
import cl.utem.vecidatocl.ui.servicios.data.ResultCallback;
import cl.utem.vecidatocl.ui.servicios.data.Servicio;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosRepoProvider;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosRepository;

/** Pruebas unitarias de CrearServicioViewModel (preservación de Idempotency-Key ante rotación). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CrearServicioViewModelTest {

    private Application app;
    private final List<String> sentKeys = new ArrayList<>();

    @Before
    public void setUp() {
        app = ApplicationProvider.getApplicationContext();
        sentKeys.clear();
        ServiciosRepoProvider.setTestOverride(new ServiciosRepository() {
            @Override
            public void obtenerPrestador(String prestadorId, ResultCallback<PrestadorPublico> cb) {
                cb.onExito(DatosDemo.PRESTADOR_B);
            }

            @Override
            public void listarOficios(ResultCallback<List<ItemCatalogo>> cb) {
                cb.onExito(DatosDemo.OFICIOS);
            }

            @Override
            public void listarSectores(ResultCallback<List<ItemCatalogo>> cb) {
                cb.onExito(DatosDemo.SECTORES);
            }

            @Override
            public void crearServicio(CrearServicioRequest req, String idempotencyKey, ResultCallback<Servicio> cb) {
                sentKeys.add(idempotencyKey);
                cb.onError(new ApiError(ApiError.SIN_RED, ApiError.RED, "timeout"));
            }

            @Override
            public void obtenerServicio(String servicioId, ResultCallback<Servicio> cb) {
                cb.onError(new ApiError(404, ApiError.NO_ENCONTRADO, "no"));
            }

            @Override
            public void cancelarServicio(String servicioId, ResultCallback<Servicio> cb) {
                cb.onError(new ApiError(404, ApiError.NO_ENCONTRADO, "no"));
            }
        });
    }

    @After
    public void tearDown() {
        ServiciosRepoProvider.setTestOverride(null);
    }

    @Test
    public void enviar_trasErrorDeRed_preservaIdempotencyKeySiRotacionRestauraMismosDatos() {
        CrearServicioViewModel vm = new CrearServicioViewModel(app);
        vm.iniciar(DatosDemo.PRESTADOR_B_ID, "2", "1");

        vm.enviar("Fuga bajo el lavaplatos");
        assertEquals(1, sentKeys.size());
        String claveOriginal = vm.getIdempotencyKey();
        assertNotNull(claveOriginal);
        assertEquals(claveOriginal, sentKeys.get(0));

        // Simula rotación: EditText restaura texto equivalente -> datosCambiaron NO borra la clave.
        vm.datosCambiaron("2", "1", "  Fuga bajo el lavaplatos  ");
        assertEquals(claveOriginal, vm.getIdempotencyKey());

        vm.enviar("Fuga bajo el lavaplatos");
        assertEquals(2, sentKeys.size());
        assertEquals(claveOriginal, sentKeys.get(1));

        // Si el usuario cambia la descripción u oficio/sector, se limpia y genera una nueva clave.
        vm.datosCambiaron("2", "1", "Fuga en la ducha");
        assertNull(vm.getIdempotencyKey());

        vm.enviar("Fuga en la ducha");
        assertEquals(3, sentKeys.size());
        assertNotNull(sentKeys.get(2));
        assertNotEquals(claveOriginal, sentKeys.get(2));
    }
}
