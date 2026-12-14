package cl.utem.vecidatocl.ui.servicios;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import cl.utem.vecidatocl.BuildConfig;
import cl.utem.vecidatocl.databinding.ActivityDemoServiciosBinding;
import cl.utem.vecidatocl.ui.servicios.data.ApiError;
import cl.utem.vecidatocl.ui.servicios.data.ApiServiciosRepo;
import cl.utem.vecidatocl.ui.servicios.data.DatosDemo;
import cl.utem.vecidatocl.ui.servicios.data.JwtUtil;
import cl.utem.vecidatocl.ui.servicios.data.ResultCallback;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosLocales;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosRepoProvider;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosRepository;
import cl.utem.vecidatocl.ui.servicios.data.SesionServicios;

/**
 * Laboratorio del Carril 3: permite ejecutar y probar ui/servicios/ SOLO, sin el Login ni el
 * Perfil de Walter. En el APK final no es la pantalla de inicio (lo es el Login); queda como
 * herramienta de prueba y se puede quitar del Manifest si se desea.
 *
 * Modo REAL: «Iniciar sesión» usa POST /v1/auth/login con las cuentas del seed
 * (cliente.a@demo.vecidato.cl / DemoVeciDato2026!) y el id de Prestador B se copia desde
 * Swagger o Postman (GET /v1/prestadores).
 */
public class DemoServiciosActivity extends AppCompatActivity {

    private ActivityDemoServiciosBinding b;
    private boolean mock;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityDemoServiciosBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setSupportActionBar(b.toolbar);

        mock = ServiciosRepoProvider.esMock();
        b.txtModo.setText(mock
                ? "Modo SIMULADO (USE_MOCK = true): datos locales, sin servidor."
                : "Modo REAL (USE_MOCK = false): " + BuildConfig.API_BASE_URL);
        b.cardSesion.setVisibility(mock ? View.GONE : View.VISIBLE);
        b.btnProbarE03.setVisibility(mock ? View.VISIBLE : View.GONE); // en vivo E03 se muestra en Postman
        if (mock) b.inputPrestadorId.setText(DatosDemo.PRESTADOR_B_ID);
        mostrarSesion();

        b.btnLogin.setOnClickListener(v -> iniciarSesion());

        // Flujo normal: igual a lo que hará el botón «Solicitar servicio» del Perfil.
        b.btnSolicitarB.setOnClickListener(v -> {
            String id = texto(b.inputPrestadorId);
            if (id.isEmpty()) {
                if (!mock) {
                    Toast.makeText(this, "Pega el id (UUID) de Prestador B desde Swagger/Postman.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                id = DatosDemo.PRESTADOR_B_ID;
            }
            // Sin nombre a propósito: la pantalla usa nombre_visible del perfil real.
            startActivity(CrearServicioActivity.crearIntent(this, id, mock ? DatosDemo.PRESTADOR_B_NOMBRE : null));
        });

        // Sin extras: comprueba los valores por defecto del contrato.
        b.btnSinExtras.setOnClickListener(v -> startActivity(new Intent(this, CrearServicioActivity.class)));

        // E03 en modo simulado: el cliente se solicita a sí mismo -> 409 PARTES_IGUALES.
        b.btnProbarE03.setOnClickListener(v -> startActivity(
                CrearServicioActivity.crearIntent(this, DatosDemo.CLIENTE_A_ID, "Yo mismo (prueba E03)")));

        b.btnMisServicios.setOnClickListener(v -> startActivity(new Intent(this, MisServiciosActivity.class)));
        b.btnBorrarLocales.setOnClickListener(v -> {
            ServiciosLocales.borrarTodo(this);
            Toast.makeText(this, "Lista local de «Mis servicios» vaciada.", Toast.LENGTH_SHORT).show();
        });
    }

    private void iniciarSesion() {
        ServiciosRepository repo = ServiciosRepoProvider.get(this);
        if (!(repo instanceof ApiServiciosRepo)) return;
        b.btnLogin.setEnabled(false);
        ((ApiServiciosRepo) repo).loginLaboratorio(this, texto(b.inputEmail), texto(b.inputPassword),
                new ResultCallback<String>() {
                    @Override
                    public void onExito(String quien) {
                        if (isFinishing()) return;
                        b.btnLogin.setEnabled(true);
                        mostrarSesion();
                        Toast.makeText(DemoServiciosActivity.this, "Sesión iniciada: " + quien,
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(ApiError error) {
                        if (isFinishing()) return;
                        b.btnLogin.setEnabled(true);
                        Toast.makeText(DemoServiciosActivity.this,
                                error.status == 401 ? "Correo o contraseña inválidos." : error.mensajeUsuario(),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void mostrarSesion() {
        String sub = JwtUtil.extraerSub(SesionServicios.obtenerToken(this));
        b.txtSesion.setText(sub == null ? "Sin sesión." : "Sesión activa · usuario " + sub);
    }

    private static String texto(EditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }
}
