package cl.utem.vecidatocl.ui.servicios;

import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import java.util.List;

import cl.utem.vecidatocl.databinding.ActivityMisServiciosBinding;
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityMisServiciosBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setSupportActionBar(b.toolbar);
        b.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        adapter = new MisServiciosAdapter(e ->
                startActivity(DetalleServicioActivity.crearIntent(this, e.servicioId, e.prestadorNombre, false)));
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
        for (ServiciosLocales.Entrada e : l) {
            ServiciosRepoProvider.get(this).obtenerServicio(e.servicioId, new ResultCallback<Servicio>() {
                @Override
                public void onExito(Servicio s) {
                    ServiciosLocales.guardar(MisServiciosActivity.this, s, e.prestadorNombre);
                    terminarUno();
                }

                @Override
                public void onError(ApiError error) {
                    terminarUno(); // se conserva el último estado conocido
                }
            });
        }
    }

    private void terminarUno() {
        pendientes--;
        if (pendientes <= 0 && !isFinishing()) {
            pendientes = 0;
            b.swipe.setRefreshing(false);
            mostrarLocales();
        }
    }
}
