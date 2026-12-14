package cl.utem.vecidatocl.ui.servicios;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.Locale;

import cl.utem.vecidatocl.databinding.ActivityDetalleServicioBinding;
import cl.utem.vecidatocl.ui.servicios.data.EstadoServicio;
import cl.utem.vecidatocl.ui.servicios.data.FormatoFecha;
import cl.utem.vecidatocl.ui.servicios.data.Servicio;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosRepoProvider;

/**
 * C2 · Detalle y estado del servicio (Acotación Figma: badge solicitado/aceptado/rechazado,
 * fecha UTC y prestador). Lee "estado_servicio", "creado_en" y "aceptado_en" de ServicioOut.
 * En la demo en vivo: Prestador B acepta desde Postman y aquí se
 * pulsa «Actualizar estado» para ver el cambio solicitado → aceptado.
 */
public class DetalleServicioActivity extends AppCompatActivity {

    public static final String EXTRA_SERVICIO_ID = "EXTRA_SERVICIO_ID";
    public static final String EXTRA_PRESTADOR_NOMBRE = "EXTRA_PRESTADOR_NOMBRE";
    public static final String EXTRA_RECIEN_CREADO = "EXTRA_RECIEN_CREADO";

    public static Intent crearIntent(Context c, String servicioId, String prestadorNombre, boolean recienCreado) {
        return new Intent(c, DetalleServicioActivity.class)
                .putExtra(EXTRA_SERVICIO_ID, servicioId)
                .putExtra(EXTRA_PRESTADOR_NOMBRE, prestadorNombre)
                .putExtra(EXTRA_RECIEN_CREADO, recienCreado);
    }

    private ActivityDetalleServicioBinding b;
    private DetalleServicioViewModel vm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityDetalleServicioBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setSupportActionBar(b.toolbar);
        b.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        String servicioId = getIntent().getStringExtra(EXTRA_SERVICIO_ID);
        if (servicioId == null) {
            finish(); // sin id no hay nada que mostrar
            return;
        }
        vm = new ViewModelProvider(this).get(DetalleServicioViewModel.class);
        vm.iniciar(servicioId, getIntent().getStringExtra(EXTRA_PRESTADOR_NOMBRE));

        b.swipe.setOnRefreshListener(vm::actualizar);
        b.btnActualizar.setOnClickListener(v -> vm.actualizar());
        b.btnReintentar.setOnClickListener(v -> vm.actualizar());
        b.btnCancelar.setOnClickListener(v -> confirmarCancelacion());
        b.btnMisServicios.setOnClickListener(v -> startActivity(new Intent(this, MisServiciosActivity.class)));

        boolean mock = ServiciosRepoProvider.esMock();
        b.cardDemo.setVisibility(mock ? View.VISIBLE : View.GONE);
        b.btnSimularAceptar.setOnClickListener(v -> vm.simularAceptacion());
        b.btnSimularRechazar.setOnClickListener(v -> vm.simularRechazo());

        observar();

        if (savedInstanceState == null && getIntent().getBooleanExtra(EXTRA_RECIEN_CREADO, false)) {
            Snackbar.make(b.getRoot(), "¡Solicitud enviada! Estado inicial: solicitado.", Snackbar.LENGTH_LONG).show();
        }
    }

    private void observar() {
        vm.getServicio().observe(this, r -> {
            b.progresoInicial.setVisibility(r.tipo == Recurso.Tipo.CARGANDO ? View.VISIBLE : View.GONE);
            b.grupoError.setVisibility(r.tipo == Recurso.Tipo.ERROR ? View.VISIBLE : View.GONE);
            b.contenido.setVisibility(r.tipo == Recurso.Tipo.EXITO ? View.VISIBLE : View.GONE);
            if (r.tipo == Recurso.Tipo.ERROR) {
                b.txtError.setText(r.error.mensajeUsuario());
            } else if (r.tipo == Recurso.Tipo.EXITO) {
                pintar(r.datos);
            }
        });

        vm.getAccionEnCurso().observe(this, enCurso -> {
            boolean ocupado = Boolean.TRUE.equals(enCurso);
            b.btnActualizar.setEnabled(!ocupado);
            b.btnCancelar.setEnabled(!ocupado);
            b.btnSimularAceptar.setEnabled(!ocupado);
            b.btnSimularRechazar.setEnabled(!ocupado);
            b.progresoAccion.setVisibility(ocupado && vm.getUltimo() != null ? View.VISIBLE : View.INVISIBLE);
            if (!ocupado) b.swipe.setRefreshing(false);
        });

        vm.getMensajes().observe(this, e -> {
            String msg = e.consumir();
            if (msg != null) Snackbar.make(b.getRoot(), msg, Snackbar.LENGTH_LONG).show();
        });
    }

    private void pintar(Servicio s) {
        EstadoServicio estado = s.getEstado();
        EstadoUi.pintarBadge(b.badgeEstado, estado, s.estado);
        b.txtExplicacion.setText(EstadoUi.explicacion(estado));

        b.txtCodigo.setText("Servicio #" + codigoCorto(s.id));
        b.txtPrestador.setText(valor(s.prestadorNombre));
        b.txtOficio.setText(valor(s.oficioNombre != null ? s.oficioNombre : s.oficioId));
        b.txtSector.setText(valor(s.sectorNombre != null ? s.sectorNombre : s.sectorId));
        b.txtDescripcion.setText(valor(s.descripcion));

        b.txtFechaUtc.setText(FormatoFecha.comoUtc(s.creadoEn));
        b.txtFechaChile.setText(FormatoFecha.comoHoraChile(s.creadoEn));
        boolean aceptado = s.aceptadoEn != null && !s.aceptadoEn.trim().isEmpty();
        b.filaAceptado.setVisibility(aceptado ? View.VISIBLE : View.GONE);
        b.txtAceptadoUtc.setText(FormatoFecha.comoUtc(s.aceptadoEn));

        b.txtUltimaConsulta.setText("Consultado a las "
                + DateFormat.format("HH:mm:ss", vm.getUltimaConsultaMs()) + " · desliza hacia abajo para actualizar");

        // Opcional del plan: «Cancelar» solo mientras está solicitado y si la API lo soporta.
        boolean puedeCancelar = ServiciosRepoProvider.CANCELAR_HABILITADO && estado.permiteCancelar();
        b.btnCancelar.setVisibility(puedeCancelar ? View.VISIBLE : View.GONE);
        b.grupoSimulacion.setVisibility(estado == EstadoServicio.SOLICITADO ? View.VISIBLE : View.GONE);
        b.txtDemoFinal.setVisibility(estado == EstadoServicio.SOLICITADO ? View.GONE : View.VISIBLE);
    }

    private void confirmarCancelacion() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("¿Cancelar la solicitud?")
                .setMessage("El prestador ya no podrá aceptarla. Esta acción no se puede deshacer.")
                .setNegativeButton("Volver", null)
                .setPositiveButton("Sí, cancelar", (d, w) -> vm.cancelar())
                .show();
    }

    private static String codigoCorto(String id) {
        if (id == null) return "—";
        String limpio = id.replace("-", "");
        return (limpio.length() > 8 ? limpio.substring(0, 8) : limpio).toUpperCase(Locale.ROOT);
    }

    private static String valor(String v) {
        return v == null || v.trim().isEmpty() ? "—" : v;
    }
}
