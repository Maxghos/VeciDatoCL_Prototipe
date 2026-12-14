package cl.utem.vecidatocl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import cl.utem.vecidatocl.ui.prestadores.ValidadorPerfil;
import cl.utem.vecidatocl.ui.servicios.data.CrearServicioRequest;
import cl.utem.vecidatocl.ui.servicios.data.DatosDemo;
import cl.utem.vecidatocl.ui.servicios.data.MockServiciosStore;

public class VistaPrestadorTest {

    @Test
    public void telefono_seNormalizaORechaza() {
        assertEquals("+56912345678", ValidadorPerfil.normalizarTelefono("9 1234 5678"));
        assertEquals("+56912345678", ValidadorPerfil.normalizarTelefono("+569 1234-5678"));
        assertEquals("", ValidadorPerfil.normalizarTelefono("  "));
        assertNull(ValidadorPerfil.normalizarTelefono("12345"));
    }

    @Test
    public void prestador_veSoloSusSolicitudes_recientesPrimero() {
        MockServiciosStore store = new MockServiciosStore();
        String cliente = DatosDemo.CLIENTE_A_ID;
        store.crear(cliente, new CrearServicioRequest(DatosDemo.PRESTADOR_B_ID, 2, 1, "Primera"), "a");
        store.crear(cliente, new CrearServicioRequest(DatosDemo.PRESTADOR_B_ID, 4, 2, "Segunda"), "b");
        store.crear(cliente, new CrearServicioRequest(DatosDemo.PRESTADOR_CARP_ID, 1, 4, "Ajena"), "c");

        assertEquals(2, store.listarRecibidas(DatosDemo.PRESTADOR_B_ID).size());
        assertEquals("Segunda", store.listarRecibidas(DatosDemo.PRESTADOR_B_ID).get(0).descripcion);
        assertEquals(0, store.listarRecibidas(DatosDemo.TERCERO_C_ID).size());
    }
}
