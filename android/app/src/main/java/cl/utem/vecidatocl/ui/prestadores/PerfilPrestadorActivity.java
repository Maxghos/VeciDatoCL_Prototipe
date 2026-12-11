package cl.utem.vecidatocl.ui.prestadores;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import cl.utem.vecidatocl.R;
import cl.utem.vecidatocl.data.model.OficioDto;
import cl.utem.vecidatocl.data.model.PrestadorDto;
import cl.utem.vecidatocl.data.model.SectorRefDto;
import cl.utem.vecidatocl.data.network.ApiClient;
import cl.utem.vecidatocl.data.network.ApiErrorParser;
import cl.utem.vecidatocl.databinding.ActivityPerfilPrestadorBinding;
import cl.utem.vecidatocl.ui.servicios.CrearServicioActivity;
import cl.utem.vecidatocl.util.IntentExtras;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Bloque A3 (Carril 2 — Walter Olarte):
 * Muestra la ficha pública del prestador desde GET /v1/prestadores/{id} (sin exponer teléfono)
 * y lanza CrearServicioActivity cumpliendo el contrato congelado de 4 extras de Intent.
 */
public class PerfilPrestadorActivity extends AppCompatActivity {

    private ActivityPerfilPrestadorBinding binding;

    private String prestadorId;
    private int filtroOficioId = -1;
    private int filtroSectorId = -1;

    private PrestadorDto currentPrestador;
    private int selectedOficioId = -1;
    private int selectedSectorId = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityPerfilPrestadorBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        prestadorId = getIntent().getStringExtra(IntentExtras.EXTRA_PRESTADOR_ID);
        filtroOficioId = getIntent().getIntExtra(IntentExtras.EXTRA_FILTRO_OFICIO_ID, -1);
        filtroSectorId = getIntent().getIntExtra(IntentExtras.EXTRA_FILTRO_SECTOR_ID, -1);

        binding.btnVolverPerfil.setOnClickListener(v -> finish());
        binding.btnSolicitarServicio.setOnClickListener(v -> lanzarCrearServicio());

        if (prestadorId == null || prestadorId.trim().isEmpty()) {
            mostrarError("No se recibió el identificador del prestador.");
            return;
        }

        cargarPerfil();
    }

    private void cargarPerfil() {
        binding.pbPerfil.setVisibility(View.VISIBLE);
        binding.tvPerfilError.setVisibility(View.GONE);
        binding.layoutContenidoPerfil.setVisibility(View.GONE);
        binding.btnSolicitarServicio.setEnabled(false);

        ApiClient.getApi(this).getPrestador(prestadorId).enqueue(new Callback<PrestadorDto>() {
            @Override
            public void onResponse(@NonNull Call<PrestadorDto> call, @NonNull Response<PrestadorDto> response) {
                binding.pbPerfil.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    currentPrestador = response.body();
                    renderPerfil(currentPrestador);
                } else {
                    mostrarError(ApiErrorParser.parseMessage(response, "No se pudo cargar el perfil del prestador."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<PrestadorDto> call, @NonNull Throwable t) {
                binding.pbPerfil.setVisibility(View.GONE);
                mostrarError("Error de conexión al cargar perfil: " + t.getLocalizedMessage());
            }
        });
    }

    private void renderPerfil(PrestadorDto p) {
        String nombre = p.nombreVisible != null ? p.nombreVisible : "Prestador";
        binding.tvPerfilNombre.setText(nombre);
        binding.tvPerfilIniciales.setText(extractInitials(nombre));
        binding.tvPerfilSubtituloOficios.setText(joinOficios(p.oficios));
        binding.tvPerfilDescripcion.setText(
                p.descripcion != null && !p.descripcion.trim().isEmpty()
                        ? p.descripcion
                        : "Prestador publicado en la comuna de Puente Alto."
        );

        binding.tvPerfilRegistrados.setText(String.valueOf(p.trabajosRegistrados));
        binding.tvPerfilConfirmados.setText(String.valueOf(p.trabajosConfirmados));

        if (p.promedio != null && p.nValoraciones > 0) {
            binding.tvPerfilValoracion.setText(String.format(
                    Locale.forLanguageTag("es-CL"),
                    "★ %.1f  ·  %d valoraciones públicas",
                    p.promedio,
                    p.nValoraciones
            ));
        } else {
            binding.tvPerfilValoracion.setText(getString(R.string.perfil_sin_valoraciones));
        }

        setupOficiosSelector(p.oficios);
        setupSectoresSelector(p.sectores);

        binding.layoutContenidoPerfil.setVisibility(View.VISIBLE);
        binding.btnSolicitarServicio.setEnabled(selectedOficioId > 0 && selectedSectorId > 0);
    }

    private void setupOficiosSelector(List<OficioDto> oficios) {
        binding.chipGroupPerfilOficios.removeAllViews();
        selectedOficioId = -1;
        if (oficios == null || oficios.isEmpty()) {
            return;
        }

        // Hereda el oficio filtrado en CatalogoActivity solo si el prestador lo declara
        int defaultId = oficios.get(0).id;
        for (OficioDto o : oficios) {
            if (o.id == filtroOficioId) {
                defaultId = o.id;
                break;
            }
        }
        selectedOficioId = defaultId;

        for (OficioDto o : oficios) {
            Chip chip = new Chip(this);
            chip.setId(View.generateViewId());
            chip.setText(o.nombre);
            chip.setCheckable(true);
            chip.setClickable(true);
            chip.setCheckedIconVisible(false);
            chip.setChipCornerRadius(48f);
            chip.setChipStrokeWidth(2f);
            chip.setChipBackgroundColorResource(R.color.chip_bg_selector);
            chip.setChipStrokeColorResource(R.color.chip_stroke_selector);
            chip.setTextColor(getResources().getColorStateList(R.color.chip_text_selector, getTheme()));
            chip.setChecked(o.id == selectedOficioId);
            chip.setOnClickListener(v -> selectedOficioId = o.id);
            binding.chipGroupPerfilOficios.addView(chip);
        }
    }

    private void setupSectoresSelector(List<SectorRefDto> sectores) {
        selectedSectorId = -1;
        if (sectores == null || sectores.isEmpty()) {
            return;
        }

        List<String> labels = new ArrayList<>();
        int defaultIndex = 0;
        for (int i = 0; i < sectores.size(); i++) {
            SectorRefDto s = sectores.get(i);
            labels.add(s.nombre);
            if (s.id == filtroSectorId) {
                defaultIndex = i;
            }
        }
        selectedSectorId = sectores.get(defaultIndex).id;

        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                labels
        );
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerPerfilSectores.setAdapter(spinnerAdapter);
        binding.spinnerPerfilSectores.setSelection(defaultIndex);
        binding.spinnerPerfilSectores.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < sectores.size()) {
                    selectedSectorId = sectores.get(position).id;
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                // Mantiene selección actual
            }
        });
    }

    private void lanzarCrearServicio() {
        if (currentPrestador == null || selectedOficioId <= 0 || selectedSectorId <= 0) {
            Toast.makeText(this, "Selecciona un oficio y sector de cobertura.", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, CrearServicioActivity.class);
        intent.putExtra(IntentExtras.EXTRA_PRESTADOR_ID, currentPrestador.id);
        intent.putExtra(IntentExtras.EXTRA_PRESTADOR_NOMBRE, currentPrestador.nombreVisible);
        intent.putExtra(IntentExtras.EXTRA_OFICIO_ID, selectedOficioId);
        intent.putExtra(IntentExtras.EXTRA_SECTOR_ID, selectedSectorId);
        startActivity(intent);
    }

    private void mostrarError(String message) {
        binding.tvPerfilError.setText(message);
        binding.tvPerfilError.setVisibility(View.VISIBLE);
    }

    private static String extractInitials(String name) {
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) {
            return "VD";
        }
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        }
        return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase(Locale.ROOT);
    }

    private static String joinOficios(List<OficioDto> list) {
        if (list == null || list.isEmpty()) {
            return "Oficio domiciliario";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(" · ");
            sb.append(list.get(i).nombre);
        }
        return sb.toString();
    }
}
