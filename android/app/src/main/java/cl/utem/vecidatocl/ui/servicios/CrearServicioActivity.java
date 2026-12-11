package cl.utem.vecidatocl.ui.servicios;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import cl.utem.vecidatocl.R;
import cl.utem.vecidatocl.util.IntentExtras;

/**
 * Esqueleto Commit 0 (Carril 3 — Ian Tseng implementará C1 en feat/android-servicios).
 * Muestra los 4 extras recibidos desde PerfilPrestadorActivity para verificar el contrato de Intent.
 */
public class CrearServicioActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_crear_servicio);

        String prestadorId = getIntent().getStringExtra(IntentExtras.EXTRA_PRESTADOR_ID);
        String prestadorNombre = getIntent().getStringExtra(IntentExtras.EXTRA_PRESTADOR_NOMBRE);
        int oficioId = getIntent().getIntExtra(IntentExtras.EXTRA_OFICIO_ID, -1);
        int sectorId = getIntent().getIntExtra(IntentExtras.EXTRA_SECTOR_ID, -1);

        TextView tvSummary = findViewById(R.id.tvStubResumenExtras);
        tvSummary.setText(
                "Contrato Intent recibido (Carril 3 · Ian Tseng):\n\n"
                        + "• EXTRA_PRESTADOR_ID: " + (prestadorId != null ? prestadorId : "(fallback demo)") + "\n"
                        + "• EXTRA_PRESTADOR_NOMBRE: " + (prestadorNombre != null ? prestadorNombre : "(fallback demo)") + "\n"
                        + "• EXTRA_OFICIO_ID: " + oficioId + "\n"
                        + "• EXTRA_SECTOR_ID: " + sectorId
        );

        findViewById(R.id.btnStubVolver).setOnClickListener(v -> finish());
    }
}
