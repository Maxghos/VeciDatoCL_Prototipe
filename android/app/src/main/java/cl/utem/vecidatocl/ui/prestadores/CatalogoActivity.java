package cl.utem.vecidatocl.ui.prestadores;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.List;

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
import cl.utem.vecidatocl.util.IntentExtras;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Bloque A2 (Carril 2 — Walter Olarte):
 * Catálogo público de prestadores con filtros combinables por oficio (4 oficios)
 * y sector de Puente Alto (GET /v1/oficios, /v1/sectores, /v1/prestadores).
 */
public class CatalogoActivity extends AppCompatActivity {

    private ActivityCatalogoBinding binding;
    private SessionManager sessionManager;
    private PrestadorAdapter adapter;

    private final List<OficioDto> oficiosList = new ArrayList<>();
    private final List<SectorDto> sectoresList = new ArrayList<>();

    private String selectedOficioCodigo = null;
    private Integer selectedOficioId = null;
    private Integer selectedSectorId = null;
    private boolean ignoreSpinnerEvent = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionManager = new SessionManager(this);

        if (!sessionManager.isLoggedIn()) {
            volverALogin();
            return;
        }

        binding = ActivityCatalogoBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setupHeader();
        setupRecyclerView();
        setupListeners();

        cargarCatalogosIniciales();
    }

    private void setupHeader() {
        String nombre = sessionManager.getNombreVisible();
        String primerNombre = "vecino";
        if (nombre != null && !nombre.trim().isEmpty()) {
            primerNombre = nombre.trim().split("\\s+")[0];
        }
        binding.tvSaludoUsuario.setText("Hola, " + primerNombre);
    }

    private void setupRecyclerView() {
        adapter = new PrestadorAdapter(this::abrirPerfilPrestador);
        binding.rvPrestadores.setLayoutManager(new LinearLayoutManager(this));
        binding.rvPrestadores.setAdapter(adapter);
    }

    private void setupListeners() {
        binding.btnCerrarSesion.setOnClickListener(v -> {
            sessionManager.clearSession();
            volverALogin();
        });

        binding.swipeRefreshCatalogo.setColorSchemeResources(R.color.veci_green_primary);
        binding.swipeRefreshCatalogo.setOnRefreshListener(this::cargarPrestadores);

        binding.btnLimpiarFiltros.setOnClickListener(v -> limpiarFiltros());

        binding.spinnerSectores.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (ignoreSpinnerEvent) {
                    ignoreSpinnerEvent = false;
                    return;
                }
                if (position == 0) {
                    selectedSectorId = null;
                } else if (position - 1 < sectoresList.size()) {
                    selectedSectorId = sectoresList.get(position - 1).id;
                }
                cargarPrestadores();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                // Sin cambios
            }
        });
    }

    private void cargarCatalogosIniciales() {
        cargarOficios();
        cargarSectores();
        cargarPrestadores();
    }

    private void cargarOficios() {
        ApiClient.getApi(this).getOficios().enqueue(new Callback<List<OficioDto>>() {
            @Override
            public void onResponse(@NonNull Call<List<OficioDto>> call, @NonNull Response<List<OficioDto>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    oficiosList.clear();
                    oficiosList.addAll(response.body());
                    renderChipsOficios();
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<OficioDto>> call, @NonNull Throwable t) {
                showError("No se pudieron cargar los oficios: " + t.getLocalizedMessage());
            }
        });
    }

    private void renderChipsOficios() {
        binding.chipGroupOficios.removeAllViews();

        Chip chipTodos = createFilterChip(getString(R.string.catalogo_todos_oficios), null, null);
        chipTodos.setChecked(selectedOficioCodigo == null);
        binding.chipGroupOficios.addView(chipTodos);

        for (OficioDto oficio : oficiosList) {
            Chip chip = createFilterChip(oficio.nombre, oficio.codigo, oficio.id);
            chip.setChecked(oficio.codigo != null && oficio.codigo.equals(selectedOficioCodigo));
            binding.chipGroupOficios.addView(chip);
        }
    }

    private Chip createFilterChip(String label, String codigo, Integer oficioId) {
        Chip chip = new Chip(this);
        chip.setId(View.generateViewId());
        chip.setText(label);
        chip.setCheckable(true);
        chip.setClickable(true);
        chip.setCheckedIconVisible(false);
        chip.setChipCornerRadius(48f);
        chip.setChipStrokeWidth(2f);
        chip.setChipBackgroundColorResource(R.color.chip_bg_selector);
        chip.setChipStrokeColorResource(R.color.chip_stroke_selector);
        chip.setTextColor(getResources().getColorStateList(R.color.chip_text_selector, getTheme()));
        chip.setOnClickListener(v -> {
            selectedOficioCodigo = codigo;
            selectedOficioId = oficioId;
            cargarPrestadores();
        });
        return chip;
    }

    private void cargarSectores() {
        ApiClient.getApi(this).getSectores().enqueue(new Callback<List<SectorDto>>() {
            @Override
            public void onResponse(@NonNull Call<List<SectorDto>> call, @NonNull Response<List<SectorDto>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    sectoresList.clear();
                    sectoresList.addAll(response.body());
                    renderSpinnerSectores();
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<SectorDto>> call, @NonNull Throwable t) {
                showError("No se pudieron cargar los sectores: " + t.getLocalizedMessage());
            }
        });
    }

    private void renderSpinnerSectores() {
        List<String> labels = new ArrayList<>();
        labels.add(getString(R.string.catalogo_todos_sectores));
        for (SectorDto s : sectoresList) {
            labels.add(s.nombre);
        }
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                labels
        );
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        ignoreSpinnerEvent = true;
        binding.spinnerSectores.setAdapter(spinnerAdapter);
    }

    private void cargarPrestadores() {
        hideError();
        if (!binding.swipeRefreshCatalogo.isRefreshing()) {
            binding.pbCatalogo.setVisibility(View.VISIBLE);
        }

        ApiClient.getApi(this)
                .getPrestadores(selectedOficioCodigo, selectedSectorId, 1, 20)
                .enqueue(new Callback<PrestadoresPageDto>() {
                    @Override
                    public void onResponse(
                            @NonNull Call<PrestadoresPageDto> call,
                            @NonNull Response<PrestadoresPageDto> response
                    ) {
                        binding.pbCatalogo.setVisibility(View.GONE);
                        binding.swipeRefreshCatalogo.setRefreshing(false);

                        if (response.isSuccessful() && response.body() != null) {
                            PrestadoresPageDto page = response.body();
                            List<PrestadorDto> items = page.items != null ? page.items : new ArrayList<>();
                            adapter.submitList(items);

                            String sufijo = page.total == 1 ? " disponible" : " disponibles";
                            binding.tvCantidadResultados.setText(page.total + sufijo);

                            boolean empty = items.isEmpty();
                            binding.rvPrestadores.setVisibility(empty ? View.GONE : View.VISIBLE);
                            binding.layoutEmptyCatalogo.setVisibility(empty ? View.VISIBLE : View.GONE);
                        } else {
                            showError(ApiErrorParser.parseMessage(response, "No se pudo consultar el catálogo."));
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<PrestadoresPageDto> call, @NonNull Throwable t) {
                        binding.pbCatalogo.setVisibility(View.GONE);
                        binding.swipeRefreshCatalogo.setRefreshing(false);
                        showError("Error de red al consultar prestadores: " + t.getLocalizedMessage());
                    }
                });
    }

    private void limpiarFiltros() {
        selectedOficioCodigo = null;
        selectedOficioId = null;
        selectedSectorId = null;
        if (binding.chipGroupOficios.getChildCount() > 0) {
            View first = binding.chipGroupOficios.getChildAt(0);
            if (first instanceof Chip) {
                ((Chip) first).setChecked(true);
            }
        }
        if (binding.spinnerSectores.getAdapter() != null && binding.spinnerSectores.getCount() > 0) {
            ignoreSpinnerEvent = true;
            binding.spinnerSectores.setSelection(0);
        }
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

    private void showError(String message) {
        binding.tvCatalogoError.setText(message);
        binding.tvCatalogoError.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        binding.tvCatalogoError.setVisibility(View.GONE);
    }

    private void volverALogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
