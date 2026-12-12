package cl.utem.vecidatocl.ui.servicios;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import cl.utem.vecidatocl.R;
import cl.utem.vecidatocl.util.IntentExtras;

/**
 * Esqueleto Commit 0 (Carril 3 — Ian Tseng implementará C2 en feat/android-servicios).
 */
public class DetalleServicioActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detalle_servicio);

        String servicioId = getIntent().getStringExtra(IntentExtras.EXTRA_SERVICIO_ID);
        TextView tvInfo = findViewById(R.id.tvStubDetalleServicio);
        tvInfo.setText("DetalleServicioActivity (Carril 3 · Ian Tseng)\nEXTRA_SERVICIO_ID: "
                + (servicioId != null ? servicioId : "(sin ID)"));

        findViewById(R.id.btnStubDetalleVolver).setOnClickListener(v -> finish());
    }
}
