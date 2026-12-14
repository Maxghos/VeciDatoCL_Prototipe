package cl.utem.vecidatocl.mock;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import cl.utem.vecidatocl.data.model.CrearRevisionRequest;
import cl.utem.vecidatocl.data.model.CrearServicioRequest;
import cl.utem.vecidatocl.data.model.LoginRequest;
import cl.utem.vecidatocl.data.model.LoginResponse;
import cl.utem.vecidatocl.data.model.MiPerfilDto;
import cl.utem.vecidatocl.data.model.OficioDto;
import cl.utem.vecidatocl.data.model.PrestadorDto;
import cl.utem.vecidatocl.data.model.PrestadoresPageDto;
import cl.utem.vecidatocl.data.model.RevisionDto;
import cl.utem.vecidatocl.data.model.SectorDto;
import cl.utem.vecidatocl.data.model.SectorRefDto;
import cl.utem.vecidatocl.data.model.ServicioDto;
import cl.utem.vecidatocl.data.network.VeciDatoApi;
import cl.utem.vecidatocl.ui.servicios.data.DatosDemo;
import cl.utem.vecidatocl.ui.servicios.data.ItemCatalogo;
import cl.utem.vecidatocl.ui.servicios.data.PrestadorPublico;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.ResponseBody;
import okio.Timeout;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * API local para trabajar sin servidor (BuildConfig.USE_MOCK = true).
 * Sigue los datos de demostración de backend/sql/seed_demo.sql.
 */
public class MockApiService implements VeciDatoApi {

    public static final String DEMO_PASSWORD = "DemoVeciDato2026!";
    public static final String CLIENTE_A_EMAIL = "cliente.a@demo.vecidato.cl";
    public static final String PRESTADOR_B_EMAIL = "prestador.b@demo.vecidato.cl";
    public static final String TERCERO_C_EMAIL = "tercero.c@demo.vecidato.cl";
    public static final String ADMIN_EMAIL = "admin@demo.vecidato.cl";

    public static final String CLIENTE_A_ID = "11111111-1111-4111-8111-111111111111";
    public static final String PRESTADOR_B_ID = "22222222-2222-4222-8222-222222222222";
    public static final String TERCERO_C_ID = "33333333-3333-4333-8333-333333333333";
    public static final String ADMIN_ID = "44444444-4444-4444-8444-444444444444";
    public static final String PRESTADOR_CARP_ID = "55555555-5555-4555-8555-555555555555";
    public static final String PRESTADOR_PINT_ID = "66666666-6666-4666-8666-666666666666";

    private static final MediaType JSON_MEDIA = MediaType.get("application/json; charset=utf-8");
    private static volatile MockApiService instance;

    private final List<OficioDto> oficios;
    private final List<SectorDto> sectores;
    private final List<PrestadorDto> prestadores;
    private final Map<String, MockAccount> accounts = new LinkedHashMap<>();
    private final Map<String, ServicioDto> servicios = new LinkedHashMap<>();
    private final Map<String, ServicioDto> idempotencyCache = new LinkedHashMap<>();
    private MockAccount activeAccount;
    private String telefonoPrestadorB = "+56922222222";

    private static final class MockAccount {
        final String id;
        final String email;
        final String rol;
        final String nombreVisible;

        MockAccount(String id, String email, String rol, String nombreVisible) {
            this.id = id;
            this.email = email;
            this.rol = rol;
            this.nombreVisible = nombreVisible;
        }
    }

    private MockApiService() {
        OficioDto carp = new OficioDto(1, "carpinteria", "Carpintería");
        OficioDto gasf = new OficioDto(2, "gasfiteria", "Gasfitería sanitaria");
        OficioDto pint = new OficioDto(3, "pintura", "Pintura");
        OficioDto cerr = new OficioDto(4, "cerrajeria", "Cerrajería");
        this.oficios = Collections.unmodifiableList(Arrays.asList(carp, gasf, pint, cerr));

        this.sectores = Collections.unmodifiableList(Arrays.asList(
                new SectorDto(1, "Plaza de Puente Alto", "Puente Alto"),
                new SectorDto(2, "Las Vizcachas", "Puente Alto"),
                new SectorDto(3, "Bajos de Mena", "Puente Alto"),
                new SectorDto(4, "Ciudad del Este", "Puente Alto"),
                new SectorDto(5, "El Peñón", "Puente Alto"),
                new SectorDto(6, "Sótero del Río", "Puente Alto"),
                new SectorDto(7, "Casas Viejas", "Puente Alto"),
                new SectorDto(8, "Gabriela", "Puente Alto"),
                new SectorDto(9, "San Carlos", "Puente Alto"),
                new SectorDto(10, "Parque San Francisco", "Puente Alto"),
                new SectorDto(11, "Nocedal", "Puente Alto"),
                new SectorDto(12, "Los Toros", "Puente Alto")
        ));

        PrestadorDto bruno = new PrestadorDto(
                PRESTADOR_B_ID,
                "Bruno Gasfiter",
                "Gasfiter sanitario y cerrajero con experiencia en Puente Alto.",
                Arrays.asList(gasf, cerr),
                Arrays.asList(
                        new SectorRefDto(1, "Plaza de Puente Alto"),
                        new SectorRefDto(2, "Las Vizcachas"),
                        new SectorRefDto(6, "Sótero del Río")
                ),
                4.8,
                12,
                18,
                14
        );

        PrestadorDto diego = new PrestadorDto(
                PRESTADOR_CARP_ID,
                "Diego Carpintero",
                "Fabricación y reparación de muebles y puertas de madera.",
                Collections.singletonList(carp),
                Arrays.asList(
                        new SectorRefDto(4, "Ciudad del Este"),
                        new SectorRefDto(5, "El Peñón"),
                        new SectorRefDto(2, "Las Vizcachas")
                ),
                4.6,
                8,
                11,
                9
        );

        PrestadorDto elena = new PrestadorDto(
                PRESTADOR_PINT_ID,
                "Elena Pintora",
                "Pintura interior, exterior y preparación superficial.",
                Collections.singletonList(pint),
                Arrays.asList(
                        new SectorRefDto(1, "Plaza de Puente Alto"),
                        new SectorRefDto(3, "Bajos de Mena"),
                        new SectorRefDto(8, "Gabriela")
                ),
                4.9,
                15,
                21,
                17
        );

        this.prestadores = new ArrayList<>(Arrays.asList(bruno, diego, elena));

        registerAccount(new MockAccount(CLIENTE_A_ID, CLIENTE_A_EMAIL, "cliente", "Ana Cliente"));
        registerAccount(new MockAccount(PRESTADOR_B_ID, PRESTADOR_B_EMAIL, "prestador", "Bruno Gasfiter"));
        registerAccount(new MockAccount(TERCERO_C_ID, TERCERO_C_EMAIL, "cliente", "Carlos Tercero"));
        registerAccount(new MockAccount(ADMIN_ID, ADMIN_EMAIL, "admin", "Admin VeciDato"));
        this.activeAccount = accounts.get(CLIENTE_A_EMAIL);
    }

    private void registerAccount(MockAccount account) {
        accounts.put(account.email.toLowerCase(Locale.ROOT), account);
    }

    public static MockApiService getInstance() {
        if (instance == null) {
            synchronized (MockApiService.class) {
                if (instance == null) {
                    instance = new MockApiService();
                }
            }
        }
        return instance;
    }

    @Override
    public Call<LoginResponse> login(LoginRequest request) {
        if (request == null || request.email == null || request.password == null) {
            return errorCall(400, "SOLICITUD_INVALIDA", "Debes ingresar correo y contraseña.");
        }
        String emailNorm = request.email.trim().toLowerCase(Locale.ROOT);
        MockAccount account = accounts.get(emailNorm);
        if (account == null || !DEMO_PASSWORD.equals(request.password)) {
            return errorCall(401, "NO_AUTENTICADO", "Credenciales inválidas. Usa una cuenta demo con clave " + DEMO_PASSWORD);
        }
        this.activeAccount = account;
        String fakeJwt = "mock.jwt." + account.rol + "." + account.id;
        return successCall(new LoginResponse(
                fakeJwt,
                "bearer",
                account.id,
                account.rol,
                account.nombreVisible
        ));
    }

    @Override
    public Call<List<OficioDto>> getOficios() {
        return successCall(new ArrayList<>(oficios));
    }

    @Override
    public Call<List<SectorDto>> getSectores() {
        return successCall(new ArrayList<>(sectores));
    }

    @Override
    public Call<PrestadoresPageDto> getPrestadores(String oficio, Integer sectorId, Integer page, Integer size) {
        int currentPage = (page != null && page >= 1) ? page : 1;
        int currentSize = (size != null && size >= 1 && size <= 50) ? size : 20;

        String oficioCode = null;
        if (oficio != null && !oficio.trim().isEmpty()) {
            String trimmed = oficio.trim();
            if (trimmed.matches("\\d+")) {
                int targetId = Integer.parseInt(trimmed);
                for (OficioDto o : oficios) {
                    if (o.id == targetId) {
                        oficioCode = o.codigo;
                        break;
                    }
                }
                if (oficioCode == null) {
                    return successCall(new PrestadoresPageDto(Collections.emptyList(), currentPage, currentSize, 0));
                }
            } else {
                oficioCode = trimmed.toLowerCase(Locale.ROOT);
            }
        }

        List<PrestadorDto> filtered = new ArrayList<>();
        for (PrestadorDto p : prestadores) {
            boolean matchesOficio = (oficioCode == null);
            if (!matchesOficio) {
                for (OficioDto o : p.oficios) {
                    if (oficioCode.equalsIgnoreCase(o.codigo)) {
                        matchesOficio = true;
                        break;
                    }
                }
            }
            boolean matchesSector = (sectorId == null || sectorId <= 0);
            if (!matchesSector) {
                for (SectorRefDto s : p.sectores) {
                    if (s.id == sectorId) {
                        matchesSector = true;
                        break;
                    }
                }
            }
            if (matchesOficio && matchesSector) {
                filtered.add(p);
            }
        }

        int total = filtered.size();
        int fromIndex = Math.min((currentPage - 1) * currentSize, total);
        int toIndex = Math.min(fromIndex + currentSize, total);
        List<PrestadorDto> pageItems = new ArrayList<>(filtered.subList(fromIndex, toIndex));
        return successCall(new PrestadoresPageDto(pageItems, currentPage, currentSize, total));
    }

    @Override
    public Call<PrestadorDto> getPrestador(String prestadorId) {
        if (prestadorId != null) {
            for (PrestadorDto p : prestadores) {
                if (prestadorId.equalsIgnoreCase(p.id)) {
                    return successCall(p);
                }
            }
        }
        return errorCall(404, "NO_ENCONTRADO", "Prestador no encontrado o no publicado.");
    }

    @Override
    public Call<ServicioDto> crearServicio(String idempotencyKey, CrearServicioRequest request) {
        if (idempotencyKey != null && idempotencyCache.containsKey(idempotencyKey)) {
            return successCall(idempotencyCache.get(idempotencyKey));
        }
        if (request == null || request.descripcion == null
                || request.descripcion.trim().length() < 3
                || request.descripcion.trim().length() > 500) {
            return errorCall(422, "VALIDACION", "La descripción debe tener entre 3 y 500 caracteres.");
        }
        MockAccount actor = activeAccount != null ? activeAccount : accounts.get(CLIENTE_A_EMAIL);
        if (actor.id.equalsIgnoreCase(request.prestadorId)) {
            return errorCall(409, "PARTES_IGUALES", "El cliente y el prestador deben ser cuentas distintas.");
        }

        PrestadorDto target = null;
        for (PrestadorDto p : prestadores) {
            if (p.id.equalsIgnoreCase(request.prestadorId)) {
                target = p;
                break;
            }
        }
        if (target == null) {
            return errorCall(404, "NO_ENCONTRADO", "El prestador seleccionado no existe o no está publicado.");
        }

        OficioDto matchedOficio = null;
        for (OficioDto o : target.oficios) {
            if (o.id == request.oficioId) {
                matchedOficio = o;
                break;
            }
        }
        if (matchedOficio == null) {
            return errorCall(422, "VALIDACION", "El prestador no tiene declarado el oficio seleccionado.");
        }

        SectorDto matchedSector = null;
        for (SectorDto s : sectores) {
            if (s.id == request.sectorId) {
                matchedSector = s;
                break;
            }
        }
        if (matchedSector == null) {
            return errorCall(422, "VALIDACION", "El sector seleccionado no es válido.");
        }

        ServicioDto created = new ServicioDto();
        created.id = UUID.randomUUID().toString();
        created.clienteId = actor.id;
        created.prestadorId = target.id;
        created.prestadorNombre = target.nombreVisible;
        created.oficioId = matchedOficio.id;
        created.oficioCodigo = matchedOficio.codigo;
        created.oficioNombre = matchedOficio.nombre;
        created.sectorId = matchedSector.id;
        created.sectorNombre = matchedSector.nombre;
        created.descripcion = request.descripcion.trim();
        created.estadoServicio = "solicitado";
        created.estadoEvidencia = "sin_evidencia";
        created.versionVigente = null;
        created.publicado = true;
        created.creadoEn = Instant.now().toString();
        created.aceptadoEn = null;

        servicios.put(created.id, created);
        if (idempotencyKey != null && !idempotencyKey.trim().isEmpty()) {
            idempotencyCache.put(idempotencyKey, created);
        }
        return successCall(created);
    }

    @Override
    public Call<ServicioDto> getServicio(String servicioId) {
        ServicioDto s = servicios.get(servicioId);
        if (s == null) {
            return errorCall(404, "NO_ENCONTRADO", "Servicio no encontrado en modo mock.");
        }
        return successCall(s);
    }

    @Override
    public Call<ServicioDto> aceptarServicio(String servicioId) {
        ServicioDto s = servicios.get(servicioId);
        if (s == null) {
            return errorCall(404, "NO_ENCONTRADO", "Servicio no encontrado.");
        }
        if (!"solicitado".equals(s.estadoServicio)) {
            return errorCall(409, "CONFLICTO_ESTADO", "Solo se puede aceptar un servicio en estado solicitado.");
        }
        s.estadoServicio = "aceptado";
        s.aceptadoEn = Instant.now().toString();
        return successCall(s);
    }

    @Override
    public Call<ServicioDto> rechazarServicio(String servicioId) {
        ServicioDto s = servicios.get(servicioId);
        if (s == null) {
            return errorCall(404, "NO_ENCONTRADO", "Servicio no encontrado.");
        }
        if (!"solicitado".equals(s.estadoServicio)) {
            return errorCall(409, "CONFLICTO_ESTADO", "Solo se puede rechazar un servicio en estado solicitado.");
        }
        s.estadoServicio = "rechazado";
        return successCall(s);
    }

    @Override
    public Call<ResponseBody> subirEvidenciasStub(String servicioId) {
        ServicioDto s = servicios.get(servicioId);
        if (s == null) {
            return errorCall(404, "NO_ENCONTRADO", "Servicio no encontrado.");
        }
        if (!"aceptado".equals(s.estadoServicio)) {
            return errorCall(409, "CONFLICTO_ESTADO", "No se puede registrar evidencia sin aceptación previa (E04).");
        }
        return errorCall(501, "NO_IMPLEMENTADO_TT2", "Carga de imágenes y Storage privado corresponde a fase TT2.");
    }

    @Override
    public Call<RevisionDto> crearRevision(String servicioId, CrearRevisionRequest request) {
        return errorCall(403, "PROHIBIDO", "Acción reservada al cliente asociado sobre evidencia vigente.");
    }

    // El único prestador con cuenta en el mock es Bruno (índice 0)
    @Override
    public Call<MiPerfilDto> getMiPerfil() {
        PrestadorDto p = prestadores.get(0);
        MiPerfilDto dto = new MiPerfilDto();
        dto.nombreVisible = p.nombreVisible;
        dto.telefono = telefonoPrestadorB;
        dto.descripcion = p.descripcion;
        dto.oficioIds = new ArrayList<>();
        for (OficioDto o : p.oficios) dto.oficioIds.add(o.id);
        dto.sectorIds = new ArrayList<>();
        for (SectorRefDto s : p.sectores) dto.sectorIds.add(s.id);
        return successCall(dto);
    }

    @Override
    public Call<MiPerfilDto> actualizarMiPerfil(MiPerfilDto nuevo) {
        if (nuevo == null || nuevo.nombreVisible == null || nuevo.nombreVisible.trim().length() < 2
                || nuevo.oficioIds == null || nuevo.oficioIds.isEmpty()
                || nuevo.sectorIds == null || nuevo.sectorIds.isEmpty()) {
            return errorCall(422, "VALIDACION", "Completa nombre, rubro y sector.");
        }
        PrestadorDto actual = prestadores.get(0);
        List<OficioDto> misOficios = new ArrayList<>();
        List<ItemCatalogo> oficiosForm = new ArrayList<>();
        for (OficioDto o : oficios) {
            if (nuevo.oficioIds.contains(o.id)) {
                misOficios.add(o);
                oficiosForm.add(new ItemCatalogo(String.valueOf(o.id), o.codigo, o.nombre));
            }
        }
        List<SectorRefDto> misSectores = new ArrayList<>();
        List<ItemCatalogo> sectoresForm = new ArrayList<>();
        for (SectorDto s : sectores) {
            if (nuevo.sectorIds.contains(s.id)) {
                misSectores.add(new SectorRefDto(s.id, s.nombre));
                sectoresForm.add(new ItemCatalogo(String.valueOf(s.id), null, s.nombre));
            }
        }
        String nombre = nuevo.nombreVisible.trim();
        prestadores.set(0, new PrestadorDto(actual.id, nombre, nuevo.descripcion, misOficios, misSectores,
                actual.promedio, actual.nValoraciones, actual.trabajosRegistrados, actual.trabajosConfirmados));
        telefonoPrestadorB = nuevo.telefono;
        // El formulario de solicitud del modo mock lee estos mismos datos
        DatosDemo.publicarPrestadorB(new PrestadorPublico(actual.id, nombre, oficiosForm, sectoresForm));
        return getMiPerfil();
    }

    private <T> Call<T> successCall(T body) {
        return new ImmediateCall<>(Response.success(body));
    }

    private <T> Call<T> errorCall(int code, String codigo, String mensaje) {
        String escapedMsg = mensaje.replace("\"", "\\\"");
        String json = "{\"codigo\":\"" + codigo + "\",\"mensaje\":\"" + escapedMsg + "\"}";
        ResponseBody errBody = ResponseBody.create(json, JSON_MEDIA);
        return new ImmediateCall<>(Response.error(code, errBody));
    }

    private static final class ImmediateCall<T> implements Call<T> {
        private final Response<T> response;
        private boolean executed = false;
        private boolean canceled = false;

        ImmediateCall(Response<T> response) {
            this.response = response;
        }

        @Override
        public Response<T> execute() throws IOException {
            executed = true;
            return response;
        }

        @Override
        public void enqueue(Callback<T> callback) {
            executed = true;
            if (!canceled && callback != null) {
                callback.onResponse(this, response);
            }
        }

        @Override
        public boolean isExecuted() {
            return executed;
        }

        @Override
        public void cancel() {
            canceled = true;
        }

        @Override
        public boolean isCanceled() {
            return canceled;
        }

        @Override
        public Call<T> clone() {
            return new ImmediateCall<>(response);
        }

        @Override
        public Request request() {
            return new Request.Builder().url("http://mock.vecidato.local/").build();
        }

        @Override
        public Timeout timeout() {
            return Timeout.NONE;
        }
    }
}
