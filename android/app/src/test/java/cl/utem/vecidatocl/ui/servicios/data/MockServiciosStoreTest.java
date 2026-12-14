package cl.utem.vecidatocl.ui.servicios.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

import org.junit.Before;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

/** Reglas del backend simulado: mismas respuestas que debe dar la API real en la demo. */
public class MockServiciosStoreTest {

    private static final String A = DatosDemo.CLIENTE_A_ID;
    private static final String B = DatosDemo.PRESTADOR_B_ID;
    private static final String C = DatosDemo.TERCERO_C_ID;

    private MockServiciosStore store;

    @Before
    public void setUp() {
        store = new MockServiciosStore(Clock.fixed(Instant.parse("2026-12-14T15:04:05Z"), ZoneOffset.UTC));
    }

    /** Oficio 2 = gasfitería (declarado por B), sector 1 = Plaza de Puente Alto. */
    private CrearServicioRequest solicitudValida(String prestador) {
        return new CrearServicioRequest(prestador, 2, 1, "  Se filtra agua bajo el lavaplatos  ");
    }

    @Test
    public void crear_devuelveSolicitadoConFechaUtcDelServidorYActorDelToken() {
        Servicio s = store.crear(A, solicitudValida(B), "k1");
        assertNotNull(s.id);
        assertEquals(EstadoServicio.SOLICITADO, s.getEstado());
        assertEquals("2026-12-14T15:04:05Z", s.creadoEn);
        assertEquals(A, s.clienteId);              // E02: el actor sale de la sesión
        assertEquals("Gasfitería sanitaria", s.oficioNombre);
        assertEquals("Plaza de Puente Alto", s.sectorNombre);
        assertEquals("Bruno Gasfiter", s.prestadorNombre);
        assertEquals("sin_evidencia", s.estadoEvidencia);
        assertNull(s.aceptadoEn);
        assertEquals("Se filtra agua bajo el lavaplatos", s.descripcion); // se recortan espacios
    }

    @Test
    public void crear_mismaIdempotencyKey_noDuplica() {
        Servicio s1 = store.crear(A, solicitudValida(B), "misma");
        Servicio s2 = store.crear(A, solicitudValida(B), "misma");
        assertEquals(s1.id, s2.id);
        assertEquals(1, store.cantidad());
        Servicio s3 = store.crear(A, solicitudValida(B), "otra");
        assertNotEquals(s1.id, s3.id);
    }

    @Test
    public void crear_mismaClaveConOtroCuerpo_409() {
        store.crear(A, solicitudValida(B), "k");
        esperarError(409, ApiError.CONFLICTO_ESTADO,
                () -> store.crear(A, new CrearServicioRequest(B, 2, 1, "otro texto"), "k"));
    }

    @Test
    public void crear_oficioNoDeclaradoPorElPrestador_422() {
        // Prestador B declara gasfitería (2) y cerrajería (4); carpintería (1) no.
        esperarError(422, ApiError.VALIDACION,
                () -> store.crear(A, new CrearServicioRequest(B, 1, 1, "Reparar puerta"), null));
    }

    @Test
    public void crear_sinToken_401() {
        esperarError(401, ApiError.NO_AUTENTICADO, () -> store.crear(null, solicitudValida(B), null));
    }

    @Test
    public void crear_aSiMismo_409PartesIguales_E03() {
        esperarError(409, ApiError.PARTES_IGUALES, () -> store.crear(A, solicitudValida(A), null));
    }

    @Test
    public void crear_descripcionCorta_422() {
        esperarError(422, ApiError.VALIDACION,
                () -> store.crear(A, new CrearServicioRequest(B, 2, 1, " ab "), null));
    }

    @Test
    public void crear_oficioInexistente_422() {
        esperarError(422, ApiError.VALIDACION,
                () -> store.crear(A, new CrearServicioRequest(B, 99, 1, "texto válido"), null));
    }

    @Test
    public void flujoDemo_prestadorAcepta() {
        Servicio s = store.crear(A, solicitudValida(B), null);
        Servicio aceptado = store.aceptar(B, s.id);
        assertEquals(EstadoServicio.ACEPTADO, aceptado.getEstado());
        assertEquals("2026-12-14T15:04:05Z", aceptado.aceptadoEn);
        assertEquals(EstadoServicio.ACEPTADO, store.obtener(A, s.id).getEstado()); // lo ve el cliente al refrescar
    }

    @Test
    public void terceroNoPuedeVerNiAceptar_403_E06() {
        Servicio s = store.crear(A, solicitudValida(B), null);
        esperarError(403, ApiError.PROHIBIDO, () -> store.obtener(C, s.id));
        esperarError(403, ApiError.PROHIBIDO, () -> store.aceptar(C, s.id));
    }

    @Test
    public void clienteNoPuedeAceptarSuPropiaSolicitud_403() {
        Servicio s = store.crear(A, solicitudValida(B), null);
        esperarError(403, ApiError.PROHIBIDO, () -> store.aceptar(A, s.id));
    }

    @Test
    public void prestadorNoPuedeCancelar_403() {
        Servicio s = store.crear(A, solicitudValida(B), null);
        esperarError(403, ApiError.PROHIBIDO, () -> store.cancelar(B, s.id));
    }

    @Test
    public void transicionDesdeEstadoFinal_409() {
        Servicio s = store.crear(A, solicitudValida(B), null);
        store.aceptar(B, s.id);
        esperarError(409, ApiError.CONFLICTO_ESTADO, () -> store.rechazar(B, s.id));
        esperarError(409, ApiError.CONFLICTO_ESTADO, () -> store.cancelar(A, s.id));
    }

    @Test
    public void cancelar_soloSiSolicitado() {
        Servicio s = store.crear(A, solicitudValida(B), null);
        assertEquals(EstadoServicio.CANCELADO, store.cancelar(A, s.id).getEstado());
    }

    @Test
    public void servicioInexistente_404() {
        esperarError(404, ApiError.NO_ENCONTRADO, () -> store.obtener(A, "no-existe"));
    }

    @Test
    public void laUiRecibeCopias_noElObjetoInterno() {
        Servicio s = store.crear(A, solicitudValida(B), null);
        s.estado = "aceptado"; // la UI "ensucia" su copia
        assertEquals(EstadoServicio.SOLICITADO, store.obtener(A, s.id).getEstado());
    }

    private static void esperarError(int status, String codigo, Runnable r) {
        try {
            r.run();
            fail("Se esperaba error " + status + " " + codigo);
        } catch (MockApiException e) {
            assertEquals(status, e.error.status);
            assertEquals(codigo, e.error.codigo);
        }
    }
}
