package cl.utem.vecidatocl.ui.prestadores;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

import cl.utem.vecidatocl.R;
import cl.utem.vecidatocl.data.model.MiPerfilDto;
import cl.utem.vecidatocl.data.model.OficioDto;
import cl.utem.vecidatocl.data.model.SectorDto;
import cl.utem.vecidatocl.data.network.ApiClient;
import cl.utem.vecidatocl.data.network.ApiErrorParser;
import cl.utem.vecidatocl.data.session.SessionManager;
import cl.utem.vecidatocl.databinding.ActivityPrestadorInicioBinding;
import cl.utem.vecidatocl.databinding.ItemSolicitudBinding;
import cl.utem.vecidatocl.ui.auth.LoginActivity;
import cl.utem.vecidatocl.ui.servicios.data.ApiError;
import cl.utem.vecidatocl.ui.servicios.data.EstadoServicio;
import cl.utem.vecidatocl.ui.servicios.data.FormatoFecha;
import cl.utem.vecidatocl.ui.servicios.data.ResultCallback;
import cl.utem.vecidatocl.ui.servicios.data.Servicio;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosRepoProvider;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Inicio del prestador: su perfil (pestaña inicial) y las solicitudes que recibió. */
public class PrestadorInicioActivity extends AppCompatActivity {

    private static final String STATE_PESTANA = "pestana_trabajos";
    private static final String STATE_CARGADO = "perfil_cargado";
    private static final String STATE_OFICIOS = "oficios";
    private static final String STATE_SECTORES = "sectores";

    private ActivityPrestadorInicioBinding binding;
    private SessionManager session;

    private final ArrayList<Integer> oficiosMarcados = new ArrayList<>();
    private final ArrayList<Integer> sectoresMarcados = new ArrayList<>();
    private boolean perfilCargado;
    private boolean enTrabajos;
    private boolean cargandoSolicitudes;

    private Call<?> llamada;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        session = new SessionManager(this);
        if (!session.isLoggedIn()) {
            irALogin();
            return;
        }
        binding = ActivityPrestadorInicioBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (savedInstanceState != null) {
            enTrabajos = savedInstanceState.getBoolean(STATE_PESTANA);
            perfilCargado = savedInstanceState.getBoolean(STATE_CARGADO);
            copiar(savedInstanceState.getIntegerArrayList(STATE_OFICIOS), oficiosMarcados);
            copiar(savedInstanceState.getIntegerArrayList(STATE_SECTORES), sectoresMarcados);
        }

        saludar();
        binding.navPerfil.setOnClickListener(v -> mostrar(false));
        binding.navTrabajos.setOnClickListener(v -> mostrar(true));
        binding.btnSalir.setOnClickListener(v -> confirmarSalida());
        binding.btnGuardar.setOnClickListener(v -> guardar());
        binding.btnActualizar.setOnClickListener(v -> cargarSolicitudes());
        binding.btnGuardar.setEnabled(false);

        cargarPerfil();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null) mostrar(enTrabajos);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_PESTANA, enTrabajos);
        outState.putBoolean(STATE_CARGADO, perfilCargado);
        outState.putIntegerArrayList(STATE_OFICIOS, oficiosMarcados);
        outState.putIntegerArrayList(STATE_SECTORES, sectoresMarcados);
    }

    @Override
    protected void onDestroy() {
        if (llamada != null) llamada.cancel();
        super.onDestroy();
    }

    private static void copiar(List<Integer> origen, List<Integer> destino) {
        if (origen != null) destino.addAll(origen);
    }

    private boolean cerrada() {
        return isFinishing() || isDestroyed();
    }

    private void saludar() {
        String nombre = session.getNombreVisible();
        binding.tvSaludo.setText(getString(R.string.prestador_saludo,
                nombre == null || nombre.trim().isEmpty() ? "prestador" : nombre.trim()));
    }

    private void mostrar(boolean trabajos) {
        enTrabajos = trabajos;
        binding.panelPerfil.setVisibility(trabajos ? View.GONE : View.VISIBLE);
        binding.panelTrabajos.setVisibility(trabajos ? View.VISIBLE : View.GONE);
        binding.lineaPerfil.setVisibility(trabajos ? View.INVISIBLE : View.VISIBLE);
        binding.lineaTrabajos.setVisibility(trabajos ? View.VISIBLE : View.INVISIBLE);
        if (trabajos) cargarSolicitudes();
    }

    // ---- Perfil --------------------------------------------------------------------------------
    // Las 4 cargas van encadenadas: una sola conexión a la vez en equipos lentos.

    private void cargarPerfil() {
        binding.pbPerfil.setVisibility(View.VISIBLE);
        pedir(ApiClient.getApi(this).getOficios(), oficios -> {
            binding.grupoOficios.removeAllViews();
            for (OficioDto o : oficios) agregarCasilla(binding.grupoOficios, o.id, o.nombre, oficiosMarcados);
            pedir(ApiClient.getApi(this).getSectores(), sectores -> {
                binding.grupoSectores.removeAllViews();
                for (SectorDto s : sectores) agregarCasilla(binding.grupoSectores, s.id, s.nombre, sectoresMarcados);
                pedir(ApiClient.getApi(this).getMiPerfil(), this::pintarPerfil);
            });
        });
    }

    private void agregarCasilla(LinearLayout grupo, int id, String nombre, ArrayList<Integer> marcados) {
        CheckBox c = (CheckBox) getLayoutInflater().inflate(R.layout.item_casilla, grupo, false);
        c.setText(nombre);
        c.setTag(id);
        c.setChecked(marcados.contains(id));
        c.setOnCheckedChangeListener((v, marcado) -> {
            if (!marcado) marcados.remove(Integer.valueOf(id));
            else if (!marcados.contains(id)) marcados.add(id);
        });
        grupo.addView(c);
    }

    private void pintarPerfil(MiPerfilDto p) {
        binding.pbPerfil.setVisibility(View.GONE);
        binding.btnGuardar.setEnabled(true);
        if (perfilCargado) return; // tras girar la pantalla se respeta lo que se estaba editando
        perfilCargado = true;
        binding.etNombre.setText(p.nombreVisible);
        binding.etTelefono.setText(p.telefono);
        binding.etDescripcion.setText(p.descripcion);
        marcar(binding.grupoOficios, oficiosMarcados, p.oficioIds);
        marcar(binding.grupoSectores, sectoresMarcados, p.sectorIds);
    }

    private void marcar(LinearLayout grupo, ArrayList<Integer> marcados, List<Integer> ids) {
        marcados.clear();
        copiar(ids, marcados);
        for (int i = 0; i < grupo.getChildCount(); i++) {
            CheckBox c = (CheckBox) grupo.getChildAt(i);
            c.setChecked(marcados.contains((Integer) c.getTag()));
        }
    }

    private void guardar() {
        MiPerfilDto p = new MiPerfilDto();
        p.nombreVisible = binding.etNombre.getText().toString().trim();
        p.descripcion = binding.etDescripcion.getText().toString().trim();
        String telefono = ValidadorPerfil.normalizarTelefono(binding.etTelefono.getText().toString());

        if (p.nombreVisible.length() < 2) {
            binding.etNombre.setError(getString(R.string.prestador_error_nombre));
            binding.etNombre.requestFocus();
            return;
        }
        if (telefono == null) {
            binding.etTelefono.setError(getString(R.string.prestador_error_telefono));
            binding.etTelefono.requestFocus();
            return;
        }
        if (oficiosMarcados.isEmpty() || sectoresMarcados.isEmpty()) {
            avisar(getString(R.string.prestador_error_seleccion));
            return;
        }
        p.telefono = telefono.isEmpty() ? null : telefono;
        p.oficioIds = new ArrayList<>(oficiosMarcados);
        p.sectorIds = new ArrayList<>(sectoresMarcados);

        binding.btnGuardar.setEnabled(false);
        binding.pbPerfil.setVisibility(View.VISIBLE);
        pedir(ApiClient.getApi(this).actualizarMiPerfil(p), guardado -> {
            binding.pbPerfil.setVisibility(View.GONE);
            binding.btnGuardar.setEnabled(true);
            binding.etTelefono.setText(guardado.telefono);
            session.guardarNombre(guardado.nombreVisible);
            saludar();
            avisar(getString(R.string.prestador_guardado));
        });
    }

    private interface Exito<T> {
        void con(T valor);
    }

    private <T> void pedir(Call<T> call, Exito<T> exito) {
        llamada = call;
        call.enqueue(new Callback<T>() {
            @Override
            public void onResponse(@NonNull Call<T> c, @NonNull Response<T> r) {
                if (c.isCanceled() || cerrada()) return;
                if (r.isSuccessful() && r.body() != null) {
                    exito.con(r.body());
                } else if (r.code() == 401) {
                    expirar();
                } else {
                    fallar(ApiErrorParser.parseMessage(r, getString(R.string.prestador_error_red)));
                }
            }

            @Override
            public void onFailure(@NonNull Call<T> c, @NonNull Throwable t) {
                if (c.isCanceled() || cerrada()) return;
                fallar(getString(R.string.prestador_error_red));
            }
        });
    }

    private void fallar(String mensaje) {
        binding.pbPerfil.setVisibility(View.GONE);
        binding.btnGuardar.setEnabled(perfilCargado);
        avisar(mensaje);
    }

    // ---- Solicitudes ---------------------------------------------------------------------------

    private void cargarSolicitudes() {
        if (cargandoSolicitudes) return;
        cargandoSolicitudes = true;
        binding.pbTrabajos.setVisibility(View.VISIBLE);
        ServiciosRepoProvider.get(this).listarRecibidas(new ResultCallback<List<Servicio>>() {
            @Override
            public void onExito(List<Servicio> lista) {
                cargandoSolicitudes = false;
                if (cerrada()) return;
                binding.pbTrabajos.setVisibility(View.GONE);
                pintarSolicitudes(lista);
            }

            @Override
            public void onError(ApiError error) {
                cargandoSolicitudes = false;
                if (cerrada()) return;
                binding.pbTrabajos.setVisibility(View.GONE);
                if (error.status == 401) expirar();
                else avisar(error.mensajeUsuario());
            }
        });
    }

    // Máximo 20 tarjetas (lo que entrega la API): no justifica un RecyclerView
    private void pintarSolicitudes(List<Servicio> lista) {
        binding.listaSolicitudes.removeAllViews();
        binding.tvVacio.setVisibility(lista.isEmpty() ? View.VISIBLE : View.GONE);
        for (Servicio s : lista) {
            ItemSolicitudBinding item =
                    ItemSolicitudBinding.inflate(getLayoutInflater(), binding.listaSolicitudes, false);
            EstadoServicio estado = s.getEstado();
            item.tvTitulo.setText(getString(R.string.prestador_solicitud_titulo, s.oficioNombre, s.sectorNombre));
            item.tvEstado.setText(estado.etiqueta);
            item.tvDescripcion.setText(s.descripcion);
            item.tvFecha.setText(FormatoFecha.comoHoraChile(s.creadoEn));
            boolean pendiente = estado == EstadoServicio.SOLICITADO;
            item.filaAcciones.setVisibility(pendiente ? View.VISIBLE : View.GONE);
            if (pendiente) {
                item.btnAceptar.setOnClickListener(v -> responder(s.id, true, item.btnAceptar, item.btnRechazar));
                item.btnRechazar.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.prestador_rechazar_pregunta)
                        .setNegativeButton(R.string.cancelar, null)
                        .setPositiveButton(R.string.prestador_rechazar,
                                (d, w) -> responder(s.id, false, item.btnAceptar, item.btnRechazar))
                        .show());
            }
            binding.listaSolicitudes.addView(item.getRoot());
        }
    }

    private void responder(String id, boolean aceptar, TextView btnAceptar, TextView btnRechazar) {
        btnAceptar.setEnabled(false); // evita doble envío
        btnRechazar.setEnabled(false);
        ServiciosRepoProvider.get(this).responder(id, aceptar, new ResultCallback<Servicio>() {
            @Override
            public void onExito(Servicio s) {
                if (!cerrada()) cargarSolicitudes();
            }

            @Override
            public void onError(ApiError error) {
                if (cerrada()) return;
                if (error.status == 401) {
                    expirar();
                    return;
                }
                avisar(error.mensajeUsuario());
                cargarSolicitudes();
            }
        });
    }

    // ---- Sesión --------------------------------------------------------------------------------

    private void avisar(String mensaje) {
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show();
    }

    private void confirmarSalida() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.cerrar_sesion_pregunta)
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.cerrar_sesion_ok, (d, w) -> expirar())
                .show();
    }

    private void expirar() {
        session.clearSessionAndLocalData();
        irALogin();
    }

    private void irALogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
