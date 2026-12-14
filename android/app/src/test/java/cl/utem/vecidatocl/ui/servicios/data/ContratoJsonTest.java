package cl.utem.vecidatocl.ui.servicios.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Test;

/**
 * Regresión del contrato: JSON tal como lo entrega el backend real (backend/contracts/api_demo.md).
 * Antes el DTO leía "estado" y la API envía "estado_servicio": todos los badges salían "Desconocido".
 */
public class ContratoJsonTest {

    private final Gson gson = new Gson();

    @Test
    public void servicioOut_seLeeCompleto() {
        String json = "{\"id\":\"f47a0000-0000-4000-8000-000000000001\","
                + "\"cliente_id\":\"2c8d0000-0000-4000-8000-000000000002\","
                + "\"prestador_id\":\"a91b0000-0000-4000-8000-000000000003\","
                + "\"prestador_nombre\":\"Bruno Gasfiter\",\"oficio_id\":2,\"oficio_codigo\":\"gasfiteria\","
                + "\"oficio_nombre\":\"Gasfitería sanitaria\",\"sector_id\":1,\"sector_nombre\":\"Plaza de Puente Alto\","
                + "\"descripcion\":\"Fuga bajo el lavaplatos de la cocina.\",\"estado_servicio\":\"aceptado\","
                + "\"estado_evidencia\":\"sin_evidencia\",\"version_vigente\":null,\"publicado\":true,"
                + "\"creado_en\":\"2026-12-07T17:30:00.123456+00:00\",\"aceptado_en\":\"2026-12-07T17:35:10.5+00:00\","
                + "\"versiones\":[],\"revisiones\":[],\"replicas\":[],\"valoracion\":null}";
        Servicio s = gson.fromJson(json, Servicio.class);
        assertEquals(EstadoServicio.ACEPTADO, s.getEstado());
        assertEquals("2", s.oficioId);
        assertEquals("1", s.sectorId);
        assertEquals("Bruno Gasfiter", s.prestadorNombre);
        assertEquals("07/12/2026 17:30:00 UTC", FormatoFecha.comoUtc(s.creadoEn));
        assertEquals("07/12/2026 17:35:10 UTC", FormatoFecha.comoUtc(s.aceptadoEn));
    }

    @Test
    public void servicioRecienCreado_aceptadoEnNulo() {
        Servicio s = gson.fromJson("{\"id\":\"x\",\"estado_servicio\":\"solicitado\",\"aceptado_en\":null}", Servicio.class);
        assertEquals(EstadoServicio.SOLICITADO, s.getEstado());
        assertNull(s.aceptadoEn);
    }

    @Test
    public void crearServicioRequest_enviaIdsEnterosYSinClienteId() {
        JsonObject o = JsonParser.parseString(gson.toJson(
                new CrearServicioRequest("a91b-uuid", 2, 1, "Fuga"))).getAsJsonObject();
        assertTrue(o.get("oficio_id").getAsJsonPrimitive().isNumber());
        assertTrue(o.get("sector_id").getAsJsonPrimitive().isNumber());
        assertFalse(o.has("cliente_id")); // E02: el actor sale del JWT
    }

    @Test
    public void prestadorItemOut_oficiosYSectores() {
        String json = "{\"id\":\"a91b\",\"nombre_visible\":\"Bruno Gasfiter\",\"descripcion\":\"...\","
                + "\"oficios\":[{\"id\":2,\"codigo\":\"gasfiteria\",\"nombre\":\"Gasfitería sanitaria\"},"
                + "{\"id\":4,\"codigo\":\"cerrajeria\",\"nombre\":\"Cerrajería\"}],"
                + "\"sectores\":[{\"id\":1,\"nombre\":\"Plaza de Puente Alto\"},{\"id\":2,\"nombre\":\"Las Vizcachas\"}],"
                + "\"promedio\":null,\"n_valoraciones\":0,\"trabajos_registrados\":0,\"trabajos_confirmados\":0}";
        PrestadorPublico p = gson.fromJson(json, PrestadorPublico.class);
        assertEquals("Bruno Gasfiter", p.nombreVisible);
        assertEquals(2, p.oficios.size());
        assertEquals("Gasfitería sanitaria", p.oficios.get(0).toString());
        assertTrue(p.declaraOficio("4"));
        assertFalse(p.declaraOficio("1"));
        assertEquals("Las Vizcachas", p.sectores.get(1).nombre);
    }

    @Test
    public void datosDemo_alineadosConSeed() {
        assertEquals(4, DatosDemo.OFICIOS.size());
        assertEquals("cerrajeria", DatosDemo.OFICIOS.get(3).codigo);
        assertEquals(12, DatosDemo.SECTORES.size());
        assertTrue(DatosDemo.PRESTADOR_B.declaraOficio("2"));
        assertFalse(DatosDemo.PRESTADOR_B.declaraOficio("1"));
    }

    @Test
    public void datosDemo_unificadoConMockApiYSeed() {
        assertEquals(cl.utem.vecidatocl.mock.MockApiService.CLIENTE_A_ID, DatosDemo.CLIENTE_A_ID);
        assertEquals(cl.utem.vecidatocl.mock.MockApiService.PRESTADOR_B_ID, DatosDemo.PRESTADOR_B_ID);
        assertEquals(cl.utem.vecidatocl.mock.MockApiService.TERCERO_C_ID, DatosDemo.TERCERO_C_ID);

        PrestadorPublico bruno = DatosDemo.prestador(cl.utem.vecidatocl.mock.MockApiService.PRESTADOR_B_ID);
        assertEquals("Bruno Gasfiter", bruno.nombreVisible);
        assertEquals(2, bruno.oficios.size());
        assertEquals(3, bruno.sectores.size());
        assertTrue(bruno.declaraOficio("2"));
        assertTrue(bruno.declaraOficio("4"));
        assertFalse(bruno.declaraOficio("1"));

        PrestadorPublico diego = DatosDemo.prestador(cl.utem.vecidatocl.mock.MockApiService.PRESTADOR_CARP_ID);
        assertEquals("Diego Carpintero", diego.nombreVisible);
        assertEquals(1, diego.oficios.size());
        assertTrue(diego.declaraOficio("1"));
        assertEquals(3, diego.sectores.size());

        PrestadorPublico elena = DatosDemo.prestador(cl.utem.vecidatocl.mock.MockApiService.PRESTADOR_PINT_ID);
        assertEquals("Elena Pintora", elena.nombreVisible);
        assertEquals(1, elena.oficios.size());
        assertTrue(elena.declaraOficio("3"));
        assertEquals(3, elena.sectores.size());
    }
}
