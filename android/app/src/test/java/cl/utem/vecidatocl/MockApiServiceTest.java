package cl.utem.vecidatocl;

import org.junit.Test;

import java.util.List;
import java.util.UUID;

import cl.utem.vecidatocl.data.model.CrearServicioRequest;
import cl.utem.vecidatocl.data.model.LoginRequest;
import cl.utem.vecidatocl.data.model.LoginResponse;
import cl.utem.vecidatocl.data.model.OficioDto;
import cl.utem.vecidatocl.data.model.PrestadorDto;
import cl.utem.vecidatocl.data.model.PrestadoresPageDto;
import cl.utem.vecidatocl.data.model.SectorDto;
import cl.utem.vecidatocl.data.model.ServicioDto;
import cl.utem.vecidatocl.mock.MockApiService;
import cl.utem.vecidatocl.util.IntentExtras;
import okhttp3.ResponseBody;
import retrofit2.Response;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Pruebas unitarias locales del contrato Android (Carril 2 — Walter Olarte).
 * Verifican coherencia del MockApiService con backend/sql/seed_demo.sql y api_demo.md.
 */
public class MockApiServiceTest {

    @Test
    public void loginValidoClienteA_devuelveJwtYRolCliente() throws Exception {
        MockApiService api = MockApiService.getInstance();
        Response<LoginResponse> resp = api.login(
                new LoginRequest(MockApiService.CLIENTE_A_EMAIL, MockApiService.DEMO_PASSWORD)
        ).execute();

        assertTrue(resp.isSuccessful());
        assertNotNull(resp.body());
        assertEquals("cliente", resp.body().rol);
        assertEquals("Ana Cliente", resp.body().nombreVisible);
        assertNotNull(resp.body().accessToken);
    }

    @Test
    public void loginClaveInvalida_devuelve401() throws Exception {
        MockApiService api = MockApiService.getInstance();
        Response<LoginResponse> resp = api.login(
                new LoginRequest(MockApiService.CLIENTE_A_EMAIL, "clave-incorrecta")
        ).execute();

        assertFalse(resp.isSuccessful());
        assertEquals(401, resp.code());
    }

    @Test
    public void catalogosBase_contienen4OficiosY12SectoresPuenteAlto() throws Exception {
        MockApiService api = MockApiService.getInstance();

        Response<List<OficioDto>> oficiosResp = api.getOficios().execute();
        assertTrue(oficiosResp.isSuccessful());
        assertNotNull(oficiosResp.body());
        assertEquals(4, oficiosResp.body().size());

        Response<List<SectorDto>> sectoresResp = api.getSectores().execute();
        assertTrue(sectoresResp.isSuccessful());
        assertNotNull(sectoresResp.body());
        assertEquals(12, sectoresResp.body().size());
        assertEquals("Puente Alto", sectoresResp.body().get(0).comuna);
    }

    @Test
    public void filtroPrestadoresPorOficioYSector_filtraCorrectamente() throws Exception {
        MockApiService api = MockApiService.getInstance();

        // Sin filtros: 3 prestadores demo
        Response<PrestadoresPageDto> allResp = api.getPrestadores(null, null, 1, 20).execute();
        assertTrue(allResp.isSuccessful());
        assertNotNull(allResp.body());
        assertEquals(3, allResp.body().total);

        // Filtro combinado: gasfiteria + Plaza de Puente Alto (sector 1) -> solo Bruno Gasfiter
        Response<PrestadoresPageDto> filteredResp = api.getPrestadores("gasfiteria", 1, 1, 20).execute();
        assertTrue(filteredResp.isSuccessful());
        assertNotNull(filteredResp.body());
        assertEquals(1, filteredResp.body().total);
        assertEquals("Bruno Gasfiter", filteredResp.body().items.get(0).nombreVisible);

        // Filtro sin coincidencia: carpinteria + Bajos de Mena (sector 3) -> 0 resultados
        Response<PrestadoresPageDto> emptyResp = api.getPrestadores("carpinteria", 3, 1, 20).execute();
        assertTrue(emptyResp.isSuccessful());
        assertNotNull(emptyResp.body());
        assertEquals(0, emptyResp.body().total);
    }

    @Test
    public void obtenerPrestadorYFlujoServicioMock_cumpleReglasBasicas() throws Exception {
        MockApiService api = MockApiService.getInstance();

        // Autenticar Cliente A
        api.login(new LoginRequest(MockApiService.CLIENTE_A_EMAIL, MockApiService.DEMO_PASSWORD)).execute();

        // Obtener perfil de Bruno Gasfiter
        Response<PrestadorDto> perfilResp = api.getPrestador(MockApiService.PRESTADOR_B_ID).execute();
        assertTrue(perfilResp.isSuccessful());
        assertNotNull(perfilResp.body());
        assertEquals("Bruno Gasfiter", perfilResp.body().nombreVisible);
        assertEquals(2, perfilResp.body().oficios.size());
        assertEquals(3, perfilResp.body().sectores.size());

        // Crear solicitud con oficio declarado (gasfiteria = 2) y sector (Plaza = 1)
        String key = UUID.randomUUID().toString();
        Response<ServicioDto> createdResp = api.crearServicio(
                key,
                new CrearServicioRequest(MockApiService.PRESTADOR_B_ID, 2, 1, "Fuga bajo el lavaplatos.")
        ).execute();
        assertTrue(createdResp.isSuccessful());
        assertNotNull(createdResp.body());
        assertEquals("solicitado", createdResp.body().estadoServicio);

        // E04: subir evidencia sin aceptar -> 409
        Response<ResponseBody> evResp = api.subirEvidenciasStub(createdResp.body().id).execute();
        assertEquals(409, evResp.code());

        // Aceptar solicitud -> aceptado
        Response<ServicioDto> accResp = api.aceptarServicio(createdResp.body().id).execute();
        assertTrue(accResp.isSuccessful());
        assertNotNull(accResp.body());
        assertEquals("aceptado", accResp.body().estadoServicio);
    }

    @Test
    public void contratoIntentExtras_mantieneNombresExactos() {
        assertEquals("EXTRA_PRESTADOR_ID", IntentExtras.EXTRA_PRESTADOR_ID);
        assertEquals("EXTRA_PRESTADOR_NOMBRE", IntentExtras.EXTRA_PRESTADOR_NOMBRE);
        assertEquals("EXTRA_OFICIO_ID", IntentExtras.EXTRA_OFICIO_ID);
        assertEquals("EXTRA_SECTOR_ID", IntentExtras.EXTRA_SECTOR_ID);
    }
}
