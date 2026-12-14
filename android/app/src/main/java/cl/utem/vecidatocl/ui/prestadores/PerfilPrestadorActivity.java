package cl.utem.vecidatocl.ui.prestadores;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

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

/** Perfil público de un prestador, con el botón para solicitar un servicio. */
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
        binding.btnCompartir.setOnClickListener(v -> compartirPerfil());
        binding.tvVerResenas.setOnClickListener(v ->
                Toast.makeText(this, R.string.proximamente_tt2, Toast.LENGTH_SHORT).show());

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
        boolean ficha = FichaDemo.aplica(p.id);
        String nombre = nombreMostrado(p);
        binding.tvPerfilNombre.setText(nombre);
        binding.tvPerfilIniciales.setText(FormatoPrestador.iniciales(nombre));
        binding.imgPerfilFoto.setVisibility(ficha ? View.VISIBLE : View.GONE);
        binding.layoutShowcase.setVisibility(ficha ? View.VISIBLE : View.GONE);
        binding.tvPerfilDescripcion.setVisibility(View.VISIBLE);
        binding.tvPerfilDescripcion.setText(p.descripcion);
        binding.tvPerfilRegistrados.setText(String.valueOf(
                ficha ? FichaDemo.REGISTRADOS : p.trabajosRegistrados));
        binding.tvPerfilConfirmados.setText(String.valueOf(
                ficha ? FichaDemo.CONFIRMADOS : p.trabajosConfirmados));

        if (ficha) {
            binding.tvPerfilMiembro.setText(R.string.ficha_miembro);
            binding.tvPerfilValoracion.setText(R.string.ficha_porcentaje);
            binding.tvPerfilClientes.setText(R.string.ficha_clientes);
            binding.tvPerfilSubtituloOficios.setText(R.string.ficha_oficios);
            binding.tvPerfilCobertura.setText(R.string.ficha_zonas);
            binding.tvPerfilCoordina.setText(getString(R.string.ficha_coordina, nombre));
        } else {
            binding.tvPerfilMiembro.setText(R.string.perfil_publicado);
            binding.tvPerfilValoracion.setText(p.promedio != null && p.nValoraciones > 0
                    ? String.format(Locale.forLanguageTag("es-CL"), "\u2605 %.1f", p.promedio)
                    : getString(R.string.perfil_sin_valoraciones));
            binding.tvPerfilClientes.setText(p.nValoraciones > 0
                    ? "\u00b7 " + p.nValoraciones + " valoraciones" : "");
            binding.tvPerfilSubtituloOficios.setText(FormatoPrestador.oficios(p.oficios));
            binding.tvPerfilCobertura.setText(joinCobertura(p.sectores));
            binding.tvPerfilCoordina.setText(getString(R.string.perfil_coordina, nombre));
        }

        elegirOficioYSector(p);
        binding.layoutContenidoPerfil.setVisibility(View.VISIBLE);
        binding.btnSolicitarServicio.setEnabled(selectedOficioId > 0 && selectedSectorId > 0);
    }

    private String nombreMostrado(PrestadorDto p) {
        if (FichaDemo.aplica(p.id)) {
            return getString(R.string.ficha_nombre);
        }
        return p.nombreVisible != null ? p.nombreVisible : "Prestador";
    }

    // Usa el oficio y sector filtrados en el catálogo; si no, los primeros del prestador
    private void elegirOficioYSector(PrestadorDto p) {
        selectedOficioId = -1;
        selectedSectorId = -1;
        if (p.oficios != null && !p.oficios.isEmpty()) {
            selectedOficioId = p.oficios.get(0).id;
            for (OficioDto o : p.oficios) {
                if (o.id == filtroOficioId) selectedOficioId = o.id;
            }
        }
        if (p.sectores != null && !p.sectores.isEmpty()) {
            selectedSectorId = p.sectores.get(0).id;
            for (SectorRefDto s : p.sectores) {
                if (s.id == filtroSectorId) selectedSectorId = s.id;
            }
        }
    }

    private void lanzarCrearServicio() {
        if (currentPrestador == null || selectedOficioId <= 0 || selectedSectorId <= 0) {
            Toast.makeText(this, "El prestador no tiene oficio o sector publicado.", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, CrearServicioActivity.class);
        intent.putExtra(IntentExtras.EXTRA_PRESTADOR_ID, currentPrestador.id);
        intent.putExtra(IntentExtras.EXTRA_PRESTADOR_NOMBRE, nombreMostrado(currentPrestador));
        intent.putExtra(IntentExtras.EXTRA_OFICIO_ID, selectedOficioId);
        intent.putExtra(IntentExtras.EXTRA_SECTOR_ID, selectedSectorId);
        startActivity(intent);
    }

    // Comparte solo datos públicos: nunca el teléfono
    private void compartirPerfil() {
        if (currentPrestador == null) {
            return;
        }
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, getString(R.string.perfil_compartir_texto,
                        nombreMostrado(currentPrestador), FormatoPrestador.oficios(currentPrestador.oficios)));
        startActivity(Intent.createChooser(send, getString(R.string.perfil_compartir)));
    }

    private static String joinCobertura(List<SectorRefDto> list) {
        StringBuilder sb = new StringBuilder("Puente Alto");
        if (list != null) {
            for (SectorRefDto s : list) {
                sb.append(" · ").append(s.nombre);
            }
        }
        return sb.toString();
    }

    private void mostrarError(String message) {
        binding.tvPerfilError.setText(message);
        binding.tvPerfilError.setVisibility(View.VISIBLE);
    }
}
