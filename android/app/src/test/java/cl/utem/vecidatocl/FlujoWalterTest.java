package cl.utem.vecidatocl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.Intent;
import android.view.View;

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
import org.robolectric.shadows.ShadowApplication;

import cl.utem.vecidatocl.data.network.ApiClient;
import cl.utem.vecidatocl.data.session.SessionManager;
import cl.utem.vecidatocl.mock.MockApiService;
import cl.utem.vecidatocl.ui.auth.LoginActivity;
import cl.utem.vecidatocl.ui.prestadores.CatalogoActivity;
import cl.utem.vecidatocl.ui.prestadores.PerfilPrestadorActivity;
import cl.utem.vecidatocl.ui.servicios.CrearServicioActivity;
import cl.utem.vecidatocl.ui.servicios.MisServiciosActivity;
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
        new SessionManager(app).clearSession();
        ApiClient.setTestOverride(MockApiService.getInstance());
    }

    @After
    public void tearDown() {
        ApiClient.setTestOverride(null);
    }

    private void idle() {
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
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
    public void catalogo_clickNavTrabajos_abreMisServiciosActivity() {
        CatalogoActivity a = abrirCatalogoLogueado();
        idle();
        a.findViewById(R.id.navTrabajos).performClick();
        idle();

        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(MisServiciosActivity.class.getName(), next.getComponent().getClassName());
    }
}
