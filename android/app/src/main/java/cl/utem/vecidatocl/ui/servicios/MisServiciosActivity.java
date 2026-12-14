package cl.utem.vecidatocl.ui.servicios;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.snackbar.Snackbar;

import java.util.List;

import cl.utem.vecidatocl.data.session.SessionManager;
import cl.utem.vecidatocl.databinding.ActivityMisServiciosBinding;
import cl.utem.vecidatocl.ui.auth.LoginActivity;
import cl.utem.vecidatocl.ui.servicios.data.ApiError;
import cl.utem.vecidatocl.ui.servicios.data.ResultCallback;
import cl.utem.vecidatocl.ui.servicios.data.Servicio;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosLocales;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosRepoProvider;

/**
 * «Mis servicios»: solicitudes creadas desde este teléfono. Al deslizar hacia abajo se
 * refresca el estado de cada una con GET /v1/servicios/{id}.
 */
public class MisServiciosActivity extends AppCompatActivity {

    private ActivityMisServiciosBinding b;
    private MisServiciosAdapter adapter;
    private int pendientes = 0;
    private int erroresRefresco = 0;
    private int eliminados404 = 0;
    private ApiError ultimoError;
    private boolean redirigiendoLogin = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityMisServiciosBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setSupportActionBar(b.toolbar);
        b.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        adapter = new MisServiciosAdapter(e -> {
            Intent intent = DetalleServicioActivity.crearIntent(this, e.servicioId, e.prestadorNombre, false);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
        });
        b.lista.setLayoutManager(new LinearLayoutManager(this));
        b.lista.setAdapter(adapter);
        b.swipe.setOnRefreshListener(this::refrescarDesdeApi);
    }

    @Override
    protected void onResume() {
        super.onResume();
        mostrarLocales(); // al volver del detalle, refleja el último estado visto
    }

    private void mostrarLocales() {
        List<ServiciosLocales.Entrada> l = ServiciosLocales.listar(this);
        adapter.setItems(l);
        b.txtVacio.setVisibility(l.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void refrescarDesdeApi() {
        List<ServiciosLocales.Entrada> l = ServiciosLocales.listar(this);
        if (l.isEmpty() || pendientes > 0) {
            b.swipe.setRefreshing(false);
            return;
        }
        pendientes = l.size();
        erroresRefresco = 0;
        eliminados404 = 0;
        ultimoError = null;
        redirigiendoLogin = false;
        for (ServiciosLocales.Entrada e : l) {
            ServiciosRepoProvider.get(this).obtenerServicio(e.servicioId, new ResultCallback<Servicio>() {
                @Override
                public void onExito(Servicio s) {
                    if (isFinishing() || isDestroyed() || redirigiendoLogin) return;
                    ServiciosLocales.guardar(MisServiciosActivity.this, s, e.prestadorNombre);
                    terminarUno();
                }

                @Override
                public void onError(ApiError error) {
                    if (isFinishing() || isDestroyed() || redirigiendoLogin) return;
                    if (error != null && (error.status == 401 || ApiError.NO_AUTENTICADO.equals(error.codigo))) {
                        redirigiendoLogin = true;
                        pendientes = 0;
                        b.swipe.setRefreshing(false);
                        new SessionManager(MisServiciosActivity.this).clearSessionAndLocalData();
                        Toast.makeText(MisServiciosActivity.this,
                                "Tu sesión expiró. Inicia sesión nuevamente.", Toast.LENGTH_LONG).show();
                        Intent login = new Intent(MisServiciosActivity.this, LoginActivity.class);
                        login.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(login);
                        finish();
                        return;
                    }
                    if (error != null && (error.status == 404 || ApiError.NO_ENCONTRADO.equals(error.codigo))) {
                        ServiciosLocales.eliminar(MisServiciosActivity.this, e.servicioId);
                        eliminados404++;
                    } else {
                        erroresRefresco++;
                        ultimoError = error;
                    }
                    terminarUno();
                }
            });
        }
    }

    private void terminarUno() {
        pendientes--;
        if (pendientes <= 0 && !isFinishing() && !isDestroyed() && !redirigiendoLogin) {
            pendientes = 0;
            b.swipe.setRefreshing(false);
            mostrarLocales();
            if (erroresRefresco > 0) {
                String msg = (erroresRefresco == 1 && ultimoError != null)
                        ? "Error al actualizar: " + ultimoError.mensajeUsuario()
                        : "No se pudieron actualizar " + erroresRefresco + " servicios.";
                Snackbar.make(b.getRoot(), msg, Snackbar.LENGTH_LONG).show();
            } else if (eliminados404 > 0) {
                String msg = eliminados404 == 1
                        ? "Se quitó 1 servicio que ya no existe en el servidor."
                        : "Se quitaron " + eliminados404 + " servicios que ya no existen en el servidor.";
                Snackbar.make(b.getRoot(), msg, Snackbar.LENGTH_LONG).show();
            }
        }
    }
}
