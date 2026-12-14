package cl.utem.vecidatocl.ui.prestadores;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import cl.utem.vecidatocl.R;
import cl.utem.vecidatocl.data.model.OficioDto;
import cl.utem.vecidatocl.data.model.PrestadorDto;
import cl.utem.vecidatocl.data.model.PrestadoresPageDto;
import cl.utem.vecidatocl.data.model.SectorDto;
import cl.utem.vecidatocl.data.network.ApiClient;
import cl.utem.vecidatocl.data.network.ApiErrorParser;
import cl.utem.vecidatocl.data.session.SessionManager;
import cl.utem.vecidatocl.databinding.ActivityCatalogoBinding;
import cl.utem.vecidatocl.ui.auth.LoginActivity;
import cl.utem.vecidatocl.ui.servicios.MisServiciosActivity;
import cl.utem.vecidatocl.util.IntentExtras;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Lista de prestadores con filtros por oficio y por sector de Puente Alto. */
public class CatalogoActivity extends AppCompatActivity {

    private static final String STATE_OFICIO_CODIGO = "state_oficio_codigo";
    private static final String STATE_OFICIO_ID = "state_oficio_id";
    private static final String STATE_SECTOR_ID = "state_sector_id";

    private ActivityCatalogoBinding binding;
    private SessionManager sessionManager;
    private PrestadorAdapter adapter;

    /** Orden en que se muestran los oficios. */
    private static final String[] ORDEN_OFICIOS = {"carpinteria", "gasfiteria", "cerrajeria", "pintura"};

    private final List<OficioDto> oficiosList = new ArrayList<>();
    private final List<SectorDto> sectoresList = new ArrayList<>();

    private String selectedOficioCodigo = null;
    private Integer selectedOficioId = null;
    private Integer selectedSectorId = null;

    private Call<List<OficioDto>> oficiosCall;
    private Call<List<SectorDto>> sectoresCall;
    private Call<PrestadoresPageDto> prestadoresCall;

    /** Sector seleccionado al abrir la pantalla (null = "Todos los sectores"). */
    private static final String SECTOR_INICIAL = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionManager = new SessionManager(this);

        if (!sessionManager.isLoggedIn()) {
            volverALogin();
            return;
        }

        if (savedInstanceState != null) {
            selectedOficioCodigo = savedInstanceState.getString(STATE_OFICIO_CODIGO, null);
            if (savedInstanceState.containsKey(STATE_OFICIO_ID)) {
                selectedOficioId = savedInstanceState.getInt(STATE_OFICIO_ID);
            }
            if (savedInstanceState.containsKey(STATE_SECTOR_ID)) {
                selectedSectorId = savedInstanceState.getInt(STATE_SECTOR_ID);
            }
        }

        binding = ActivityCatalogoBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setupHeader();
        setupRecyclerView();
        setupListeners();

        cargarCatalogosIniciales();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (selectedOficioCodigo != null) {
            outState.putString(STATE_OFICIO_CODIGO, selectedOficioCodigo);
        }
        if (selectedOficioId != null) {
            outState.putInt(STATE_OFICIO_ID, selectedOficioId);
        }
        if (selectedSectorId != null) {
            outState.putInt(STATE_SECTOR_ID, selectedSectorId);
        }
    }

    @Override
    protected void onDestroy() {
        cancelarLlamadas();
        super.onDestroy();
    }

    private void cancelarLlamadas() {
        if (oficiosCall != null) {
            oficiosCall.cancel();
            oficiosCall = null;
        }
        if (sectoresCall != null) {
            sectoresCall.cancel();
            sectoresCall = null;
        }
        if (prestadoresCall != null) {
            prestadoresCall.cancel();
            prestadoresCall = null;
        }
    }

    private void setupHeader() {
        String nombre = sessionManager.getNombreVisible();
        String primerNombre = "vecino";
        if (nombre != null && !nombre.trim().isEmpty()) {
            primerNombre = nombre.trim().split("\\s+")[0];
        }
        binding.tvSaludoUsuario.setText(getString(R.string.home_saludo, primerNombre));

        String rol = sessionManager.getRol();
        if ("admin".equalsIgnoreCase(rol)) {
            binding.tvAvisoRol.setText(R.string.catalogo_aviso_rol_admin);
            binding.tvAvisoRol.setVisibility(View.VISIBLE);
        } else if ("prestador".equalsIgnoreCase(rol)) {
            binding.tvAvisoRol.setText(R.string.catalogo_aviso_rol_prestador);
            binding.tvAvisoRol.setVisibility(View.VISIBLE);
        } else {
            binding.tvAvisoRol.setVisibility(View.GONE);
        }
    }

    private void setupRecyclerView() {
        adapter = new PrestadorAdapter(this::abrirPerfilPrestador);
        binding.rvPrestadores.setLayoutManager(new LinearLayoutManager(this));
        binding.rvPrestadores.setAdapter(adapter);
    }

    private void setupListeners() {
        binding.btnCerrarSesion.setOnClickListener(v -> confirmarCierreSesion());

        View.OnClickListener avisoTt2 = v ->
                Toast.makeText(this, R.string.proximamente_tt2, Toast.LENGTH_SHORT).show();
        binding.boxBusqueda.setOnClickListener(avisoTt2);
        binding.btnNotificaciones.setOnClickListener(avisoTt2);
        binding.navTrabajos.setOnClickListener(v ->
                startActivity(new Intent(this, MisServiciosActivity.class)));
        binding.navContactados.setOnClickListener(avisoTt2);
        binding.tvCambiar.setOnClickListener(avisoTt2);
        binding.tvVerTodos.setOnClickListener(v -> verTodos());

        binding.swipeRefreshCatalogo.setColorSchemeResources(R.color.veci_green_primary);
        binding.swipeRefreshCatalogo.setOnRefreshListener(this::refrescarCatalogo);

        binding.btnLimpiarFiltros.setOnClickListener(v -> limpiarFiltros());

        binding.spinnerSectores.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                Integer elegido = position > 0 && position - 1 < sectoresList.size()
                        ? sectoresList.get(position - 1).id : null;
                // Consulta solo si el sector cambió, para no repetir llamadas
                if (!Objects.equals(elegido, selectedSectorId)) {
                    selectedSectorId = elegido;
                    cargarPrestadores();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                // Sin cambios
            }
        });
    }

    private void cargarCatalogosIniciales() {
        cargarOficios();
        cargarSectores(); // al terminar, selecciona el sector inicial y busca
    }

    private void refrescarCatalogo() {
        if (oficiosList.isEmpty()) {
            cargarOficios();
        }
        if (sectoresList.isEmpty()) {
            cargarSectores();
        } else {
            cargarPrestadores();
        }
    }

    private void cargarOficios() {
        if (oficiosCall != null) {
            oficiosCall.cancel();
        }
        oficiosCall = ApiClient.getApi(this).getOficios();
        oficiosCall.enqueue(new Callback<List<OficioDto>>() {
            @Override
            public void onResponse(@NonNull Call<List<OficioDto>> call, @NonNull Response<List<OficioDto>> response) {
                if (call.isCanceled() || isFinishing() || isDestroyed()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    oficiosList.clear();
                    oficiosList.addAll(response.body());
                    renderChipsOficios();
                } else {
                    showError(ApiErrorParser.parseMessage(response, "No se pudieron cargar los oficios."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<OficioDto>> call, @NonNull Throwable t) {
                if (call.isCanceled() || isFinishing() || isDestroyed()) {
                    return;
                }
                showError(mensajeErrorRed("No se pudieron cargar los oficios", t));
            }
        });
    }

    private void renderChipsOficios() {
        binding.chipGroupOficios.removeAllViews();
        for (String codigo : ORDEN_OFICIOS) {
            for (OficioDto oficio : oficiosList) {
                if (codigo.equals(oficio.codigo)) {
                    binding.chipGroupOficios.addView(createFilterChip(oficio));
                }
            }
        }
        pintarChips();
    }

    private Chip createFilterChip(OficioDto oficio) {
        Chip chip = new Chip(this);
        chip.setId(View.generateViewId());
        chip.setTag(oficio.codigo);
        chip.setText("gasfiteria".equals(oficio.codigo) ? "Gasfiter\u00eda" : oficio.nombre);
        float dp = getResources().getDisplayMetrics().density;
        chip.setEnsureMinTouchTargetSize(false);
        chip.setChipMinHeight(41f * dp);
        chip.setShapeAppearanceModel(
                chip.getShapeAppearanceModel().toBuilder()
                        .setAllCornerSizes(21f * dp)
                        .build());
        chip.setChipStrokeWidth(dp);
        chip.setChipStartPadding(9f * dp);
        chip.setChipEndPadding(9f * dp);
        chip.setTextSize(13f);
        chip.setTypeface(ResourcesCompat.getFont(this, R.font.lato_bold));
        chip.setTextColor(ContextCompat.getColor(this, R.color.fig_green_dark));
        chip.setOnClickListener(v -> {
            boolean repetido = oficio.codigo.equals(selectedOficioCodigo);
            selectedOficioCodigo = repetido ? null : oficio.codigo;
            selectedOficioId = repetido ? null : oficio.id;
            pintarChips();
            cargarPrestadores();
        });
        return chip;
    }

    private void pintarChips() {
        for (int i = 0; i < binding.chipGroupOficios.getChildCount(); i++) {
            Chip chip = (Chip) binding.chipGroupOficios.getChildAt(i);
            Object codigo = chip.getTag();
            boolean on = selectedOficioCodigo != null && selectedOficioCodigo.equals(codigo);
            chip.setChipBackgroundColorResource(on ? R.color.fig_soft : R.color.fig_white);
            chip.setChipStrokeColorResource(on ? R.color.fig_green : R.color.fig_border);
        }
    }

    private void cargarSectores() {
        if (sectoresCall != null) {
            sectoresCall.cancel();
        }
        sectoresCall = ApiClient.getApi(this).getSectores();
        sectoresCall.enqueue(new Callback<List<SectorDto>>() {
            @Override
            public void onResponse(@NonNull Call<List<SectorDto>> call, @NonNull Response<List<SectorDto>> response) {
                if (call.isCanceled() || isFinishing() || isDestroyed()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    sectoresList.clear();
                    sectoresList.addAll(response.body());
                    renderSpinnerSectores();
                } else {
                    showError(ApiErrorParser.parseMessage(response, "No se pudieron cargar los sectores."));
                }
                cargarPrestadores();
            }

            @Override
            public void onFailure(@NonNull Call<List<SectorDto>> call, @NonNull Throwable t) {
                if (call.isCanceled() || isFinishing() || isDestroyed()) {
                    return;
                }
                cargarPrestadores();
                showError(mensajeErrorRed("No se pudieron cargar los sectores", t));
            }
        });
    }

    private void renderSpinnerSectores() {
        List<String> labels = new ArrayList<>();
        labels.add(getString(R.string.home_sector_todos));
        for (SectorDto s : sectoresList) {
            labels.add(s.nombre);
        }
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                this,
                R.layout.item_spinner_sector,
                labels
        );
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerSectores.setAdapter(spinnerAdapter);
        restaurarOSeleccionarSectorInicial();
    }

    private void restaurarOSeleccionarSectorInicial() {
        if (selectedSectorId != null) {
            int posicion = 0;
            for (int i = 0; i < sectoresList.size(); i++) {
                if (sectoresList.get(i).id == selectedSectorId) {
                    posicion = i + 1;
                    break;
                }
            }
            if (posicion == 0) {
                selectedSectorId = null;
            }
            binding.spinnerSectores.setSelection(posicion, false);
        } else {
            seleccionarSectorInicial();
        }
    }

    private void seleccionarSectorInicial() {
        selectedSectorId = null;
        int posicion = 0;
        for (int i = 0; i < sectoresList.size(); i++) {
            if (SECTOR_INICIAL != null && SECTOR_INICIAL.equals(sectoresList.get(i).nombre)) {
                posicion = i + 1;
                selectedSectorId = sectoresList.get(i).id;
                break;
            }
        }
        binding.spinnerSectores.setSelection(posicion, false);
    }

    private void cargarPrestadores() {
        hideError();
        if (!binding.swipeRefreshCatalogo.isRefreshing()) {
            binding.pbCatalogo.setVisibility(View.VISIBLE);
        }

        if (prestadoresCall != null) {
            prestadoresCall.cancel();
        }
        prestadoresCall = ApiClient.getApi(this)
                .getPrestadores(selectedOficioCodigo, selectedSectorId, 1, 20);
        prestadoresCall.enqueue(new Callback<PrestadoresPageDto>() {
            @Override
            public void onResponse(
                    @NonNull Call<PrestadoresPageDto> call,
                    @NonNull Response<PrestadoresPageDto> response
            ) {
                if (call.isCanceled() || isFinishing() || isDestroyed()) {
                    return;
                }
                binding.pbCatalogo.setVisibility(View.GONE);
                binding.swipeRefreshCatalogo.setRefreshing(false);

                if (response.isSuccessful() && response.body() != null) {
                    PrestadoresPageDto page = response.body();
                    List<PrestadorDto> items = page.items != null ? page.items : new ArrayList<>();
                    adapter.submitList(items);
                    pintarChips();

                    String sufijo = page.total == 1 ? " disponible" : " disponibles";
                    binding.tvCantidadResultados.setText(page.total + sufijo);

                    boolean empty = items.isEmpty();
                    binding.rvPrestadores.setVisibility(empty ? View.GONE : View.VISIBLE);
                    binding.layoutEmptyCatalogo.setVisibility(empty ? View.VISIBLE : View.GONE);
                } else {
                    adapter.submitList(Collections.emptyList());
                    binding.rvPrestadores.setVisibility(View.GONE);
                    binding.layoutEmptyCatalogo.setVisibility(View.GONE);
                    binding.tvCantidadResultados.setText("");
                    showError(ApiErrorParser.parseMessage(response, "No se pudo consultar el catálogo."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<PrestadoresPageDto> call, @NonNull Throwable t) {
                if (call.isCanceled() || isFinishing() || isDestroyed()) {
                    return;
                }
                binding.pbCatalogo.setVisibility(View.GONE);
                binding.swipeRefreshCatalogo.setRefreshing(false);
                adapter.submitList(Collections.emptyList());
                binding.rvPrestadores.setVisibility(View.GONE);
                binding.layoutEmptyCatalogo.setVisibility(View.GONE);
                binding.tvCantidadResultados.setText("");
                showError(mensajeErrorRed("Error de red al consultar prestadores", t));
            }
        });
    }

    private void limpiarFiltros() {
        selectedOficioCodigo = null;
        selectedOficioId = null;
        seleccionarSectorInicial();
        pintarChips();
        cargarPrestadores();
    }

    private void verTodos() {
        selectedOficioCodigo = null;
        selectedOficioId = null;
        selectedSectorId = null;
        if (binding.spinnerSectores.getCount() > 0) {
            binding.spinnerSectores.setSelection(0, false);
        }
        pintarChips();
        cargarPrestadores();
    }

    private void abrirPerfilPrestador(PrestadorDto prestador) {
        Intent intent = new Intent(this, PerfilPrestadorActivity.class);
        intent.putExtra(IntentExtras.EXTRA_PRESTADOR_ID, prestador.id);
        if (selectedOficioId != null) {
            intent.putExtra(IntentExtras.EXTRA_FILTRO_OFICIO_ID, selectedOficioId);
        }
        if (selectedSectorId != null) {
            intent.putExtra(IntentExtras.EXTRA_FILTRO_SECTOR_ID, selectedSectorId);
        }
        startActivity(intent);
    }

    private static String mensajeErrorRed(String prefijo, Throwable t) {
        String detalle = t != null ? t.getLocalizedMessage() : null;
        return detalle != null && !detalle.trim().isEmpty()
                ? prefijo + ": " + detalle
                : prefijo + ".";
    }

    private void showError(String message) {
        binding.tvCatalogoError.setText(message);
        binding.tvCatalogoError.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        binding.tvCatalogoError.setVisibility(View.GONE);
    }

    private void confirmarCierreSesion() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.cerrar_sesion_pregunta)
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.cerrar_sesion_ok, (d, w) -> {
                    sessionManager.clearSessionAndLocalData();
                    volverALogin();
                })
                .show();
    }

    private void volverALogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
