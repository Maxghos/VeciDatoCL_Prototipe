package cl.utem.vecidatocl.ui.servicios;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.Locale;

import cl.utem.vecidatocl.data.session.SessionManager;
import cl.utem.vecidatocl.databinding.ActivityDetalleServicioBinding;
import cl.utem.vecidatocl.ui.auth.LoginActivity;
import cl.utem.vecidatocl.ui.servicios.data.ApiError;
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
    private String servicioIdArg;
    private boolean redirigiendoLogin = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityDetalleServicioBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setSupportActionBar(b.toolbar);
        b.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        String servicioId = getIntent().getStringExtra(EXTRA_SERVICIO_ID);
        if (servicioId == null || servicioId.trim().isEmpty()) {
            finish(); // sin id no hay nada que mostrar
            return;
        }
        servicioIdArg = servicioId.trim();
        vm = new ViewModelProvider(this).get(DetalleServicioViewModel.class);
        vm.iniciar(servicioIdArg, getIntent().getStringExtra(EXTRA_PRESTADOR_NOMBRE));

        b.swipe.setOnRefreshListener(vm::actualizar);
        b.btnActualizar.setOnClickListener(v -> vm.actualizar());
        b.btnReintentar.setOnClickListener(v -> vm.actualizar());
        b.btnCancelar.setOnClickListener(v -> confirmarCancelacion());
        b.btnMisServicios.setOnClickListener(v -> {
            Intent intent = new Intent(this, MisServiciosActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
        });
        b.btnCopiarId.setOnClickListener(v -> copiarServicioId());
        b.filaIdCompleto.setOnClickListener(v -> copiarServicioId());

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
                if (manejarNoAutenticado(r.error)) return;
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

        vm.getErrores().observe(this, e -> {
            ApiError error = e.consumir();
            if (error != null) {
                manejarNoAutenticado(error);
            }
        });
    }

    private boolean manejarNoAutenticado(ApiError error) {
        if (error != null && (error.status == 401 || ApiError.NO_AUTENTICADO.equals(error.codigo))) {
            if (!redirigiendoLogin) {
                redirigiendoLogin = true;
                new SessionManager(this).clearSessionAndLocalData();
                Toast.makeText(this, "Tu sesión expiró. Inicia sesión nuevamente.", Toast.LENGTH_LONG).show();
                Intent login = new Intent(this, LoginActivity.class);
                login.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(login);
                finish();
            }
            return true;
        }
        return false;
    }

    private void pintar(Servicio s) {
        EstadoServicio estado = s.getEstado();
        EstadoUi.pintarBadge(b.badgeEstado, estado, s.estado);
        b.txtExplicacion.setText(EstadoUi.explicacion(estado));

        b.txtCodigo.setText("Servicio #" + codigoCorto(s.id));
        boolean tieneId = s.id != null && !s.id.trim().isEmpty();
        b.txtServicioIdCompleto.setText(tieneId ? s.id.trim() : "—");
        b.btnCopiarId.setEnabled(tieneId);

        b.txtPrestador.setText(valor(s.prestadorNombre));
        b.txtOficio.setText(valor(s.oficioNombre != null ? s.oficioNombre : s.oficioId));
        b.txtSector.setText(valor(s.sectorNombre != null ? s.sectorNombre : s.sectorId));
        b.txtDescripcion.setText(valor(s.descripcion));

        b.txtFechaUtc.setText(FormatoFecha.comoUtc(s.creadoEn));
        b.txtFechaChile.setText(FormatoFecha.comoHoraChile(s.creadoEn));
        boolean aceptado = s.aceptadoEn != null && !s.aceptadoEn.trim().isEmpty();
        b.filaAceptado.setVisibility(aceptado ? View.VISIBLE : View.GONE);
        if (aceptado) {
            b.txtAceptadoUtc.setText(FormatoFecha.comoUtc(s.aceptadoEn));
            b.txtAceptadoChile.setText(FormatoFecha.comoHoraChile(s.aceptadoEn));
        }

        b.txtUltimaConsulta.setText("Consultado a las "
                + DateFormat.format("HH:mm:ss", vm.getUltimaConsultaMs()) + " · desliza hacia abajo para actualizar");

        // Opcional del plan: «Cancelar» solo mientras está solicitado y si la API lo soporta.
        boolean puedeCancelar = ServiciosRepoProvider.CANCELAR_HABILITADO && estado.permiteCancelar();
        b.btnCancelar.setVisibility(puedeCancelar ? View.VISIBLE : View.GONE);
        b.grupoSimulacion.setVisibility(estado == EstadoServicio.SOLICITADO ? View.VISIBLE : View.GONE);
        b.txtDemoFinal.setVisibility(estado == EstadoServicio.SOLICITADO ? View.GONE : View.VISIBLE);
    }

    private void copiarServicioId() {
        Servicio actual = vm != null ? vm.getUltimo() : null;
        String id = actual != null && actual.id != null && !actual.id.trim().isEmpty()
                ? actual.id.trim()
                : servicioIdArg;
        if (id == null || id.isEmpty()) return;
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("service_id", id));
            Snackbar.make(b.getRoot(), "ID del servicio copiado", Snackbar.LENGTH_SHORT).show();
        }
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
