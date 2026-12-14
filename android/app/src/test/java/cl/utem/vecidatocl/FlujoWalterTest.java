package cl.utem.vecidatocl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ApplicationProvider;

import com.google.android.material.chip.Chip;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import cl.utem.vecidatocl.data.model.LoginResponse;
import cl.utem.vecidatocl.data.network.ApiClient;
import cl.utem.vecidatocl.data.session.SessionManager;
import cl.utem.vecidatocl.mock.MockApiService;
import cl.utem.vecidatocl.ui.auth.LoginActivity;
import cl.utem.vecidatocl.ui.prestadores.CatalogoActivity;
import cl.utem.vecidatocl.ui.prestadores.PerfilPrestadorActivity;
import cl.utem.vecidatocl.ui.prestadores.PrestadorInicioActivity;
import cl.utem.vecidatocl.ui.servicios.CrearServicioActivity;
import cl.utem.vecidatocl.ui.servicios.DetalleServicioActivity;
import cl.utem.vecidatocl.ui.servicios.data.ApiError;
import cl.utem.vecidatocl.ui.servicios.data.CrearServicioRequest;
import cl.utem.vecidatocl.ui.servicios.data.DatosDemo;
import cl.utem.vecidatocl.ui.servicios.data.ItemCatalogo;
import cl.utem.vecidatocl.ui.servicios.data.MockServiciosRepo;
import cl.utem.vecidatocl.ui.servicios.data.PrestadorPublico;
import cl.utem.vecidatocl.ui.servicios.data.ResultCallback;
import cl.utem.vecidatocl.ui.servicios.data.Servicio;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosLocales;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosRepoProvider;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosRepository;
import cl.utem.vecidatocl.ui.servicios.data.SesionServicios;
import cl.utem.vecidatocl.util.IntentExtras;

/** Pruebas del flujo login, catálogo, perfil y solicitud, sin emulador (Robolectric). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FlujoWalterTest {

    private Application app;

    @Before
    public void setUp() {
        app = ApplicationProvider.getApplicationContext();
        new SessionManager(app).clearSessionAndLocalData();
        ServiciosRepoProvider.setTestOverride(null);
        ApiClient.setTestOverride(MockApiService.getInstance());
    }

    @After
    public void tearDown() {
        ServiciosRepoProvider.setTestOverride(null);
        ApiClient.setTestOverride(null);
        if (app != null) {
            new SessionManager(app).clearSessionAndLocalData();
        }
    }

    private void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static String jwtConExp(long expEpochSeg) {
        Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
        String hdr = enc.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String pay = enc.encodeToString(("{\"sub\":\"11111111-1111-4111-8111-111111111111\",\"exp\":"
                + expEpochSeg + "}").getBytes(StandardCharsets.UTF_8));
        return hdr + "." + pay + ".firma";
    }

    @Test
    public void login_conCredencialesDemo_guardaSesionYNavegaACatalogo() {
        ActivityController<LoginActivity> c = Robolectric.buildActivity(LoginActivity.class).setup();
        LoginActivity a = c.get();
        a.findViewById(R.id.btnIniciarSesion).performClick();
        idle();

        SessionManager s = new SessionManager(app);
        assertTrue(s.isLoggedIn());
        assertNotNull(s.getAccessToken());
        assertEquals("cliente", s.getRol());
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertEquals(CatalogoActivity.class.getName(), next.getComponent().getClassName());
    }

    @Test
    public void login_enModoRealSinOverride_noPrellenaPasswordHastaTocarDemo() {
        ApiClient.setTestOverride(null);
        LoginActivity a = Robolectric.buildActivity(LoginActivity.class).setup().get();
        android.widget.EditText etPassword = a.findViewById(R.id.etPassword);
        if (BuildConfig.USE_MOCK) {
            assertEquals(MockApiService.DEMO_PASSWORD, etPassword.getText().toString());
        } else {
            assertEquals("", etPassword.getText().toString());
        }
        assertEquals(View.VISIBLE, a.findViewById(R.id.tvModoConexion).getVisibility());

        a.findViewById(R.id.btnDemoClienteA).performClick();
        assertEquals(MockApiService.DEMO_PASSWORD, etPassword.getText().toString());
    }

    @Test
    public void login_conClaveIncorrecta_muestraErrorYNoGuardaSesion() {
        LoginActivity a = Robolectric.buildActivity(LoginActivity.class).setup().get();
        ((android.widget.EditText) a.findViewById(R.id.etPassword)).setText("mala");
        a.findViewById(R.id.btnIniciarSesion).performClick();
        idle();

        assertFalse(new SessionManager(app).isLoggedIn());
        assertEquals(View.VISIBLE, a.findViewById(R.id.tvLoginError).getVisibility());
        assertEquals(null, Shadows.shadowOf(a).getNextStartedActivity());
    }

    @Test
    public void login_correoVacio_noLlamaALaApi() {
        LoginActivity a = Robolectric.buildActivity(LoginActivity.class).setup().get();
        ((android.widget.EditText) a.findViewById(R.id.etEmail)).setText("");
        a.findViewById(R.id.btnIniciarSesion).performClick();
        idle();
        assertFalse(new SessionManager(app).isLoggedIn());
    }

    @Test
    public void catalogo_sinSesion_redirigeALogin() {
        CatalogoActivity a = Robolectric.buildActivity(CatalogoActivity.class).setup().get();
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(LoginActivity.class.getName(), next.getComponent().getClassName());
    }

    private CatalogoActivity abrirCatalogoLogueado() {
        LoginActivity l = Robolectric.buildActivity(LoginActivity.class).setup().get();
        l.findViewById(R.id.btnIniciarSesion).performClick();
        idle();
        return Robolectric.buildActivity(CatalogoActivity.class).setup().get();
    }

    private int cantidadTarjetas(CatalogoActivity a) {
        RecyclerView rv = a.findViewById(R.id.rvPrestadores);
        return rv.getAdapter() == null ? 0 : rv.getAdapter().getItemCount();
    }

    @Test
    public void catalogo_filtraPorOficioYSector_sinCrashes() {
        CatalogoActivity a = abrirCatalogoLogueado();
        idle();
        int todos = cantidadTarjetas(a);
        assertTrue("Debe mostrar prestadores de demo", todos >= 2);

        com.google.android.material.chip.ChipGroup g = a.findViewById(R.id.chipGroupOficios);
        assertEquals("4 oficios, como en la Figura 7b", 4, g.getChildCount());
        int minimo = todos;
        for (int i = 0; i < g.getChildCount(); i++) {
            ((Chip) g.getChildAt(i)).performClick();
            idle();
            int n = cantidadTarjetas(a);
            assertTrue("Filtro oficio no puede agrandar la lista", n <= todos);
            minimo = Math.min(minimo, n);
        }
        assertTrue("Algun oficio debe filtrar", minimo < todos);

        a.findViewById(R.id.btnLimpiarFiltros).performClick();
        idle();
        assertEquals(todos, cantidadTarjetas(a));

        android.widget.Spinner sp = a.findViewById(R.id.spinnerSectores);
        assertTrue(sp.getCount() >= 12);
        for (int i = 0; i < sp.getCount(); i++) {
            sp.setSelection(i);
            idle();
            cantidadTarjetas(a); // no debe lanzar excepcion
        }
    }

    @Test
    public void flujoCompleto_catalogoAPerfilYSolicitar_enviaLos4Extras() {
        CatalogoActivity a = abrirCatalogoLogueado();
        idle();
        RecyclerView rv = a.findViewById(R.id.rvPrestadores);
        rv.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        rv.layout(0, 0, 1080, 1920);
        RecyclerView.ViewHolder vh = rv.findViewHolderForAdapterPosition(0);
        assertNotNull(vh);
        vh.itemView.performClick();

        Intent aPerfil = Shadows.shadowOf(a).getNextStartedActivity();
        assertEquals(PerfilPrestadorActivity.class.getName(), aPerfil.getComponent().getClassName());
        String id = aPerfil.getStringExtra(IntentExtras.EXTRA_PRESTADOR_ID);
        assertNotNull(id);

        PerfilPrestadorActivity p = Robolectric.buildActivity(PerfilPrestadorActivity.class, aPerfil).setup().get();
        idle();
        assertEquals(View.VISIBLE, p.findViewById(R.id.layoutContenidoPerfil).getVisibility());
        assertTrue(p.findViewById(R.id.btnSolicitarServicio).isEnabled());

        android.widget.TextView boton = p.findViewById(R.id.btnSolicitarServicio);
        assertEquals("Solicitar servicio", boton.getText().toString());
        assertEquals(View.VISIBLE, p.findViewById(R.id.tvPerfilDescripcion).getVisibility());
        boton.performClick();
        Intent aCrear = Shadows.shadowOf(p).getNextStartedActivity();
        assertEquals(CrearServicioActivity.class.getName(), aCrear.getComponent().getClassName());
        assertEquals(id, aCrear.getStringExtra(IntentExtras.EXTRA_PRESTADOR_ID));
        assertNotNull(aCrear.getStringExtra(IntentExtras.EXTRA_PRESTADOR_NOMBRE));
        assertTrue(aCrear.getIntExtra(IntentExtras.EXTRA_OFICIO_ID, -1) > 0);
        assertTrue(aCrear.getIntExtra(IntentExtras.EXTRA_SECTOR_ID, -1) > 0);
    }

    @Test
    public void perfil_sinIdDePrestador_muestraError() {
        PerfilPrestadorActivity p = Robolectric.buildActivity(PerfilPrestadorActivity.class).setup().get();
        assertEquals(View.VISIBLE, p.findViewById(R.id.tvPerfilError).getVisibility());
    }

    @Test
    public void login_trasIniciarSesion_sesionServiciosLeeMismoAccessToken() {
        LoginActivity a = Robolectric.buildActivity(LoginActivity.class).setup().get();
        a.findViewById(R.id.btnIniciarSesion).performClick();
        idle();

        String expectedToken = new SessionManager(app).getAccessToken();
        assertNotNull(expectedToken);
        assertFalse(expectedToken.trim().isEmpty());
        assertEquals(expectedToken.trim(), SesionServicios.obtenerToken(app));
    }

    @Test
    public void catalogo_delCliente_noMuestraMisTrabajos() {
        CatalogoActivity a = abrirCatalogoLogueado();
        idle();
        assertEquals(null, a.findViewById(R.id.navTrabajos));
    }

    @Test
    public void login_comoPrestador_abreSuInicioConSuPerfil() {
        LoginActivity l = Robolectric.buildActivity(LoginActivity.class).setup().get();
        l.findViewById(R.id.btnDemoPrestadorB).performClick();
        l.findViewById(R.id.btnIniciarSesion).performClick();
        idle();

        Intent next = Shadows.shadowOf(l).getNextStartedActivity();
        assertEquals(PrestadorInicioActivity.class.getName(), next.getComponent().getClassName());

        PrestadorInicioActivity p = Robolectric.buildActivity(PrestadorInicioActivity.class).setup().get();
        idle();
        TextView nombre = p.findViewById(R.id.etNombre);
        assertEquals("Bruno Gasfiter", nombre.getText().toString());
        p.findViewById(R.id.navTrabajos).performClick();
        assertEquals(View.VISIBLE, p.findViewById(R.id.panelTrabajos).getVisibility());
    }

    @Test
    public void sessionManager_enModoReal_rechazaMockYExpiradosYAceptaJwtVigente() {
        ApiClient.setTestOverride(null);
        SessionManager s = new SessionManager(app);

        Servicio local = new Servicio();
        local.id = "11111111-2222-4333-8444-555555555555";
        local.estado = "solicitado";
        ServiciosLocales.guardar(app, local, "Bruno Gasfiter");
        assertFalse(ServiciosLocales.listar(app).isEmpty());

        // 1. mock.jwt.* debe rechazarse en modo real y limpiar datos locales
        s.saveSession(new LoginResponse("mock.jwt.cliente." + MockApiService.CLIENTE_A_ID,
                "bearer", MockApiService.CLIENTE_A_ID, "cliente", "Ana"));
        if (!BuildConfig.USE_MOCK) {
            assertFalse(s.isLoggedIn());
            assertTrue(ServiciosLocales.listar(app).isEmpty());
        } else {
            assertTrue(s.isLoggedIn());
        }

        // 2. JWT expirado debe rechazarse en modo real
        long ahora = System.currentTimeMillis() / 1000L;
        s.saveSession(new LoginResponse(jwtConExp(ahora - 120),
                "bearer", MockApiService.CLIENTE_A_ID, "cliente", "Ana"));
        if (!BuildConfig.USE_MOCK) {
            assertFalse(s.isLoggedIn());
        } else {
            assertTrue(s.isLoggedIn());
        }

        // 3. JWT vigente real debe aceptarse
        s.saveSession(new LoginResponse(jwtConExp(ahora + 3600),
                "bearer", MockApiService.CLIENTE_A_ID, "cliente", "Ana"));
        assertTrue(s.isLoggedIn());
    }

    @Test
    public void planB_mockServiciosRepo_logueadoComoPrestadorB_enforzaE03PartesIguales() {
        new SessionManager(app).saveSession(new LoginResponse(
                "mock.jwt.prestador." + MockApiService.PRESTADOR_B_ID,
                "bearer",
                MockApiService.PRESTADOR_B_ID,
                "prestador",
                "Bruno Gasfiter"
        ));

        MockServiciosRepo repo = MockServiciosRepo.getInstance();
        repo.setAppContext(app);

        AtomicReference<ApiError> errorRef = new AtomicReference<>();
        repo.crearServicio(
                new CrearServicioRequest(MockApiService.PRESTADOR_B_ID, 2, 1, "Auto solicitud E03"),
                "key-e03",
                new ResultCallback<Servicio>() {
                    @Override
                    public void onExito(Servicio resultado) {
                    }

                    @Override
                    public void onError(ApiError error) {
                        errorRef.set(error);
                    }
                }
        );

        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(700));
        assertNotNull(errorRef.get());
        assertEquals(409, errorRef.get().status);
        assertEquals(ApiError.PARTES_IGUALES, errorRef.get().codigo);
    }

    @Test
    public void detalleServicio_muestraUuidCompletoYCopiaAlPortapapeles() {
        String uuid = "99999999-8888-4777-8666-555555555555";
        Servicio s = new Servicio();
        s.id = uuid;
        s.estado = "aceptado";
        s.prestadorId = MockApiService.PRESTADOR_B_ID;
        s.prestadorNombre = "Bruno Gasfiter";
        s.oficioId = "2";
        s.oficioNombre = "Gasfitería sanitaria";
        s.sectorId = "1";
        s.sectorNombre = "Plaza de Puente Alto";
        s.descripcion = "Reparación bajo el lavaplatos";
        s.creadoEn = "2026-12-14T15:04:05Z";
        s.aceptadoEn = "2026-12-14T15:10:00Z";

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
                cb.onExito(s);
            }

            @Override
            public void obtenerServicio(String servicioId, ResultCallback<Servicio> cb) {
                cb.onExito(s);
            }

            @Override
            public void cancelarServicio(String servicioId, ResultCallback<Servicio> cb) {
                cb.onExito(s);
            }
        });

        DetalleServicioActivity d = Robolectric.buildActivity(
                DetalleServicioActivity.class,
                DetalleServicioActivity.crearIntent(app, uuid, "Bruno Gasfiter", false)
        ).setup().get();
        idle();

        TextView tvUuid = d.findViewById(R.id.txtServicioIdCompleto);
        assertEquals(uuid, tvUuid.getText().toString());
        assertEquals(View.VISIBLE, d.findViewById(R.id.filaAceptado).getVisibility());
        TextView tvAceptadoChile = d.findViewById(R.id.txtAceptadoChile);
        assertEquals("14/12/2026 12:10:00 (hora Chile)", tvAceptadoChile.getText().toString());

        d.findViewById(R.id.btnCopiarId).performClick();
        idle();

        ClipboardManager cm = (ClipboardManager) app.getSystemService(Context.CLIPBOARD_SERVICE);
        assertNotNull(cm);
        assertTrue(cm.hasPrimaryClip());
        ClipData clip = cm.getPrimaryClip();
        assertNotNull(clip);
        assertEquals(uuid, clip.getItemAt(0).getText().toString());
    }

    @Test
    public void detalleServicio_con401_limpiaSesionYRedirigeALogin() {
        new SessionManager(app).saveSession(new LoginResponse(
                jwtConExp((System.currentTimeMillis() / 1000L) + 3600),
                "bearer",
                MockApiService.CLIENTE_A_ID,
                "cliente",
                "Ana Cliente"
        ));

        ServiciosRepoProvider.setTestOverride(new ServiciosRepository() {
            @Override
            public void obtenerPrestador(String prestadorId, ResultCallback<PrestadorPublico> cb) {
                cb.onError(new ApiError(401, ApiError.NO_AUTENTICADO, "expired"));
            }

            @Override
            public void listarOficios(ResultCallback<List<ItemCatalogo>> cb) {
                cb.onError(new ApiError(401, ApiError.NO_AUTENTICADO, "expired"));
            }

            @Override
            public void listarSectores(ResultCallback<List<ItemCatalogo>> cb) {
                cb.onError(new ApiError(401, ApiError.NO_AUTENTICADO, "expired"));
            }

            @Override
            public void crearServicio(CrearServicioRequest req, String idempotencyKey, ResultCallback<Servicio> cb) {
                cb.onError(new ApiError(401, ApiError.NO_AUTENTICADO, "expired"));
            }

            @Override
            public void obtenerServicio(String servicioId, ResultCallback<Servicio> cb) {
                cb.onError(new ApiError(401, ApiError.NO_AUTENTICADO, "expired"));
            }

            @Override
            public void cancelarServicio(String servicioId, ResultCallback<Servicio> cb) {
                cb.onError(new ApiError(401, ApiError.NO_AUTENTICADO, "expired"));
            }
        });

        DetalleServicioActivity d = Robolectric.buildActivity(
                DetalleServicioActivity.class,
                DetalleServicioActivity.crearIntent(app, "99999999-8888-4777-8666-555555555555", "Bruno", false)
        ).setup().get();
        idle();

        assertEquals(null, new SessionManager(app).getAccessToken());
        Intent next = Shadows.shadowOf(d).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(LoginActivity.class.getName(), next.getComponent().getClassName());
    }

    @Test
    public void crearServicio_con401_limpiaSesionYRedirigeALogin() {
        new SessionManager(app).saveSession(new LoginResponse(
                jwtConExp((System.currentTimeMillis() / 1000L) + 3600),
                "bearer",
                MockApiService.CLIENTE_A_ID,
                "cliente",
                "Ana Cliente"
        ));

        ServiciosRepoProvider.setTestOverride(new ServiciosRepository() {
            @Override
            public void obtenerPrestador(String prestadorId, ResultCallback<PrestadorPublico> cb) {
                cb.onError(new ApiError(401, ApiError.NO_AUTENTICADO, "expired"));
            }

            @Override
            public void listarOficios(ResultCallback<List<ItemCatalogo>> cb) {
                cb.onError(new ApiError(401, ApiError.NO_AUTENTICADO, "expired"));
            }

            @Override
            public void listarSectores(ResultCallback<List<ItemCatalogo>> cb) {
                cb.onError(new ApiError(401, ApiError.NO_AUTENTICADO, "expired"));
            }

            @Override
            public void crearServicio(CrearServicioRequest req, String idempotencyKey, ResultCallback<Servicio> cb) {
                cb.onError(new ApiError(401, ApiError.NO_AUTENTICADO, "expired"));
            }

            @Override
            public void obtenerServicio(String servicioId, ResultCallback<Servicio> cb) {
                cb.onError(new ApiError(401, ApiError.NO_AUTENTICADO, "expired"));
            }

            @Override
            public void cancelarServicio(String servicioId, ResultCallback<Servicio> cb) {
                cb.onError(new ApiError(401, ApiError.NO_AUTENTICADO, "expired"));
            }
        });

        CrearServicioActivity cs = Robolectric.buildActivity(
                CrearServicioActivity.class,
                CrearServicioActivity.crearIntent(app, MockApiService.PRESTADOR_B_ID, "Bruno", 2, 1)
        ).setup().get();
        idle();

        assertEquals(null, new SessionManager(app).getAccessToken());
        Intent next = Shadows.shadowOf(cs).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(LoginActivity.class.getName(), next.getComponent().getClassName());
    }

    @Test
    public void catalogo_rotacionConservaFiltro_yMuestraConteo() {
        LoginActivity l = Robolectric.buildActivity(LoginActivity.class).setup().get();
        l.findViewById(R.id.btnIniciarSesion).performClick();
        idle();

        ActivityController<CatalogoActivity> controller = Robolectric.buildActivity(CatalogoActivity.class).setup();
        CatalogoActivity a = controller.get();
        idle();

        TextView tvCantidad = a.findViewById(R.id.tvCantidadResultados);
        assertEquals(View.VISIBLE, tvCantidad.getVisibility());
        assertTrue(tvCantidad.getText().toString().contains("disponible"));

        com.google.android.material.chip.ChipGroup g = a.findViewById(R.id.chipGroupOficios);
        ((Chip) g.getChildAt(0)).performClick(); // carpinteria -> 1 resultado
        idle();
        int filtradosAntes = cantidadTarjetas(a);
        assertEquals(1, filtradosAntes);

        android.os.Bundle saved = new android.os.Bundle();
        controller.saveInstanceState(saved).pause().stop().destroy();

        CatalogoActivity recreada = Robolectric.buildActivity(CatalogoActivity.class).setup(saved).get();
        idle();
        assertEquals(filtradosAntes, cantidadTarjetas(recreada));
    }
}
