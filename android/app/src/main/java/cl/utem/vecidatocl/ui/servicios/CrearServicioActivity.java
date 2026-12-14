package cl.utem.vecidatocl.ui.servicios;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import java.util.List;
import java.util.Locale;

import cl.utem.vecidatocl.data.session.SessionManager;
import cl.utem.vecidatocl.databinding.ActivityCrearServicioBinding;
import cl.utem.vecidatocl.ui.auth.LoginActivity;
import cl.utem.vecidatocl.ui.servicios.data.ApiError;
import cl.utem.vecidatocl.ui.servicios.data.DatosDemo;
import cl.utem.vecidatocl.ui.servicios.data.ItemCatalogo;
import cl.utem.vecidatocl.ui.servicios.data.Servicio;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosLocales;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosRepoProvider;
import cl.utem.vecidatocl.ui.servicios.data.ValidadorSolicitud;

/**
 * C1 · Crear solicitud de servicio.
 *
 * CONTRATO DE INTENT (backend/contracts/api_demo.md §4): el botón «Solicitar servicio»
 * de PerfilPrestadorActivity (Walter) abre esta Activity con:
 *   EXTRA_PRESTADOR_ID     String UUID   (obligatorio; sin él se usa Prestador B de demo)
 *   EXTRA_PRESTADOR_NOMBRE String        (opcional; si falta se usa nombre_visible del perfil)
 *   EXTRA_OFICIO_ID        int           (opcional; preselecciona el oficio)
 *   EXTRA_SECTOR_ID        int           (opcional; preselecciona el sector)
 * Los desplegables solo muestran los oficios que el prestador declara y los sectores que
 * cubre, así POST /v1/servicios nunca falla por la FK oficio_del_prestador.
 */
public class CrearServicioActivity extends AppCompatActivity {

    /** El valor es igual al nombre: funciona con la constante o con el texto literal. */
    public static final String EXTRA_PRESTADOR_ID = "EXTRA_PRESTADOR_ID";
    public static final String EXTRA_PRESTADOR_NOMBRE = "EXTRA_PRESTADOR_NOMBRE";
    public static final String EXTRA_OFICIO_ID = "EXTRA_OFICIO_ID";
    public static final String EXTRA_SECTOR_ID = "EXTRA_SECTOR_ID";

    /** Atajo para Walter: startActivity(CrearServicioActivity.crearIntent(this, id, nombre, oficioId, sectorId)). */
    public static Intent crearIntent(Context context, String prestadorId, String prestadorNombre,
                                     int oficioId, int sectorId) {
        Intent i = crearIntent(context, prestadorId, prestadorNombre);
        if (oficioId > 0) i.putExtra(EXTRA_OFICIO_ID, oficioId);
        if (sectorId > 0) i.putExtra(EXTRA_SECTOR_ID, sectorId);
        return i;
    }

    public static Intent crearIntent(Context context, String prestadorId, String prestadorNombre) {
        return new Intent(context, CrearServicioActivity.class)
                .putExtra(EXTRA_PRESTADOR_ID, prestadorId)
                .putExtra(EXTRA_PRESTADOR_NOMBRE, prestadorNombre);
    }

    private ActivityCrearServicioBinding b;
    private CrearServicioViewModel vm;
    private String prestadorNombre;
    private boolean redirigiendoLogin = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityCrearServicioBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        setSupportActionBar(b.toolbar);
        b.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        Intent i = getIntent();
        String prestadorId = i.getStringExtra(EXTRA_PRESTADOR_ID);
        prestadorNombre = i.getStringExtra(EXTRA_PRESTADOR_NOMBRE);
        boolean usaDefaults = prestadorId == null || prestadorId.trim().isEmpty();
        if (usaDefaults) {
            prestadorId = DatosDemo.PRESTADOR_POR_DEFECTO_ID;
            prestadorNombre = DatosDemo.PRESTADOR_POR_DEFECTO_NOMBRE;
        }
        mostrarPrestador(prestadorNombre);
        b.bannerDemo.setVisibility(usaDefaults || ServiciosRepoProvider.esMock() ? View.VISIBLE : View.GONE);
        b.bannerDemo.setText(usaDefaults
                ? "Modo prueba: se abrió sin datos del Perfil, se usa Prestador B de demo."
                : "Modo simulado (USE_MOCK = true): la solicitud no llega al servidor.");

        vm = new ViewModelProvider(this).get(CrearServicioViewModel.class);
        vm.iniciar(prestadorId.trim(), extraEntero(i, EXTRA_OFICIO_ID), extraEntero(i, EXTRA_SECTOR_ID));

        configurarFormulario();
        observar();
    }

    /** Lee un id entero aunque Walter lo envíe como int o como String; null si no viene. */
    private static String extraEntero(Intent i, String clave) {
        int n = i.getIntExtra(clave, -1);
        if (n > 0) return String.valueOf(n);
        Integer desdeTexto = ValidadorSolicitud.aEntero(i.getStringExtra(clave));
        return desdeTexto != null ? String.valueOf(desdeTexto) : null;
    }

    private void mostrarPrestador(String nombre) {
        String n = nombre == null || nombre.trim().isEmpty() ? "Prestador" : nombre.trim();
        b.txtPrestadorNombre.setText(n);
        b.txtPrestadorInicial.setText(n.substring(0, 1).toUpperCase(Locale.ROOT));
    }

    private void configurarFormulario() {
        b.dropOficio.setOnItemClickListener((parent, view, pos, id) -> {
            vm.oficioSeleccionado = (ItemCatalogo) parent.getItemAtPosition(pos);
            b.layoutOficio.setError(null);
            notificarCambioDatos(texto());
        });
        b.dropSector.setOnItemClickListener((parent, view, pos, id) -> {
            vm.sectorSeleccionado = (ItemCatalogo) parent.getItemAtPosition(pos);
            b.layoutSector.setError(null);
            notificarCambioDatos(texto());
        });
        b.layoutDescripcion.setCounterMaxLength(ValidadorSolicitud.DESCRIPCION_MAX);
        b.inputDescripcion.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                String textoActual = s == null ? "" : s.toString();
                notificarCambioDatos(textoActual);
                // Si ya se mostró un error y el texto ahora es válido, se limpia al instante.
                if (b.layoutDescripcion.getError() != null
                        && ValidadorSolicitud.validarDescripcion(textoActual) == null) {
                    b.layoutDescripcion.setError(null);
                }
            }
        });
        b.inputDescripcion.setOnFocusChangeListener((v, tieneFoco) -> {
            // Valida al salir del campo, no mientras el usuario escribe.
            if (!tieneFoco && texto().length() > 0) {
                b.layoutDescripcion.setError(ValidadorSolicitud.validarDescripcion(texto()));
            }
        });
        b.btnReintentarCatalogos.setOnClickListener(v -> vm.cargarOpciones());
        b.btnEnviar.setOnClickListener(v -> {
            b.txtErrorEnvio.setVisibility(View.GONE);
            vm.enviar(texto());
        });
    }

    private void notificarCambioDatos(String descripcion) {
        String oficioId = vm.oficioSeleccionado != null ? vm.oficioSeleccionado.id : null;
        String sectorId = vm.sectorSeleccionado != null ? vm.sectorSeleccionado.id : null;
        vm.datosCambiaron(oficioId, sectorId, descripcion);
    }

    private void observar() {
        vm.getOpciones().observe(this, r -> {
            boolean cargando = r.tipo == Recurso.Tipo.CARGANDO;
            b.progresoCatalogos.setVisibility(cargando ? View.VISIBLE : View.GONE);
            b.grupoErrorCatalogos.setVisibility(r.tipo == Recurso.Tipo.ERROR ? View.VISIBLE : View.GONE);
            b.btnEnviar.setEnabled(r.tipo == Recurso.Tipo.EXITO);
            if (r.tipo == Recurso.Tipo.ERROR) {
                if (manejarNoAutenticado(r.error)) return;
                b.txtErrorCatalogos.setText("No se pudo cargar el perfil del prestador. " + r.error.mensajeUsuario());
            } else if (r.tipo == Recurso.Tipo.EXITO) {
                if (prestadorNombre == null || prestadorNombre.trim().isEmpty()) {
                    prestadorNombre = r.datos.nombrePrestador;
                    mostrarPrestador(prestadorNombre);
                }
                llenar(b.dropOficio, r.datos.oficios, vm.oficioSeleccionado);
                llenar(b.dropSector, r.datos.sectores, vm.sectorSeleccionado);
            }
        });

        vm.getValidacion().observe(this, v -> {
            b.layoutOficio.setError(v.errorOficio);
            b.layoutSector.setError(v.errorSector);
            b.layoutDescripcion.setError(v.errorDescripcion);
            if (v.errorPrestador != null) mostrarErrorEnvio(v.errorPrestador);
        });

        vm.getEnvio().observe(this, r -> {
            boolean cargando = r.tipo == Recurso.Tipo.CARGANDO;
            b.progreso.setVisibility(cargando ? View.VISIBLE : View.GONE);
            b.btnEnviar.setEnabled(!cargando && esExito(vm.getOpciones().getValue()));
            b.btnEnviar.setText(cargando ? "Enviando…" : "Enviar solicitud");
            b.dropOficio.setEnabled(!cargando);
            b.dropSector.setEnabled(!cargando);
            b.inputDescripcion.setEnabled(!cargando);

            if (r.tipo == Recurso.Tipo.EXITO) {
                irAlDetalle(r.datos);
            } else if (r.tipo == Recurso.Tipo.ERROR) {
                if (manejarNoAutenticado(r.error)) return;
                mostrarErrorEnvio(r.error.mensajeUsuario());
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

    private void llenar(AutoCompleteTextView drop, List<ItemCatalogo> items, ItemCatalogo seleccionado) {
        drop.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, items));
        // Restaura la selección del ViewModel (preselección por extras o tras rotar).
        // filter=false evita que el desplegable quede filtrado a un solo elemento.
        if (seleccionado != null) drop.setText(seleccionado.toString(), false);
    }

    private void irAlDetalle(@NonNull Servicio servicio) {
        ServiciosLocales.guardar(this, servicio, prestadorNombre);
        startActivity(DetalleServicioActivity.crearIntent(this, servicio.id, prestadorNombre, true));
        finish(); // "Atrás" desde el detalle vuelve al Perfil, no al formulario ya enviado.
    }

    private void mostrarErrorEnvio(String mensaje) {
        b.txtErrorEnvio.setText(mensaje);
        b.txtErrorEnvio.setVisibility(View.VISIBLE);
    }

    private String texto() {
        return b.inputDescripcion.getText() == null ? "" : b.inputDescripcion.getText().toString();
    }

    private static boolean esExito(Recurso<?> r) {
        return r != null && r.tipo == Recurso.Tipo.EXITO;
    }
}
