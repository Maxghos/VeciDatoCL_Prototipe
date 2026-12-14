package cl.utem.vecidatocl.ui.servicios.data;

import android.content.Context;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.reflect.Type;
import java.util.List;
import java.util.concurrent.TimeUnit;

import cl.utem.vecidatocl.BuildConfig;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Implementación real (USE_MOCK = false) contra FastAPI en BuildConfig.API_BASE_URL
 * (http://10.0.2.2:8000/ = "localhost" del PC visto desde el emulador).
 *
 * - Agrega "Authorization: Bearer &lt;jwt&gt;" en cada request (el backend saca el actor del token).
 * - Traduce cualquier error HTTP o de red a {@link ApiError}.
 * - Retrofit en Android entrega los callbacks en el hilo principal.
 */
public class ApiServiciosRepo implements ServiciosRepository {

    private static final Type TIPO_LISTA = new TypeToken<List<ItemCatalogo>>() { }.getType();

    private final ServiciosApi api;
    private final Gson gson = new Gson();

    public ApiServiciosRepo(Context context) {
        Context app = context.getApplicationContext();

        HttpLoggingInterceptor log = new HttpLoggingInterceptor();
        log.setLevel(BuildConfig.DEBUG ? HttpLoggingInterceptor.Level.BASIC : HttpLoggingInterceptor.Level.NONE);
        log.redactHeader("Authorization"); // nunca imprimir el JWT en Logcat

        OkHttpClient http = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .addInterceptor(chain -> {
                    Request original = chain.request();
                    Request.Builder b = original.newBuilder()
                            .header("Accept", "application/json");
                    if (!original.url().encodedPath().endsWith("/auth/login")) {
                        String token = SesionServicios.obtenerToken(app);
                        if (token != null) b.header("Authorization", "Bearer " + token);
                    }
                    return chain.proceed(b.build());
                })
                .addInterceptor(log)
                .build();

        api = new Retrofit.Builder()
                .baseUrl(BuildConfig.API_BASE_URL)
                .client(http)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ServiciosApi.class);
    }

    /**
     * Login de laboratorio (POST /v1/auth/login): guarda el access_token donde lo lee
     * SesionServicios y devuelve "nombre_visible (rol)". No es parte del flujo final.
     */
    public void loginLaboratorio(Context context, String email, String password, ResultCallback<String> cb) {
        JsonObject body = new JsonObject();
        body.addProperty("email", email);
        body.addProperty("password", password);
        Context app = context.getApplicationContext();
        api.login(body).enqueue(new Adaptador<>(cb, j -> {
            SesionServicios.guardarTokenManual(app, j.get("access_token").getAsString());
            return j.get("nombre_visible").getAsString() + " (" + j.get("rol").getAsString() + ")";
        }));
    }

    @Override
    public void obtenerPrestador(String prestadorId, ResultCallback<PrestadorPublico> cb) {
        api.obtenerPrestador(prestadorId).enqueue(new Adaptador<>(cb, p -> p));
    }

    @Override
    public void listarOficios(ResultCallback<List<ItemCatalogo>> cb) {
        api.listarOficios().enqueue(new Adaptador<>(cb, this::comoLista));
    }

    @Override
    public void listarSectores(ResultCallback<List<ItemCatalogo>> cb) {
        api.listarSectores().enqueue(new Adaptador<>(cb, this::comoLista));
    }

    @Override
    public void crearServicio(CrearServicioRequest req, String idempotencyKey, ResultCallback<Servicio> cb) {
        api.crearServicio(idempotencyKey, req).enqueue(new Adaptador<>(cb, s -> s));
    }

    @Override
    public void obtenerServicio(String servicioId, ResultCallback<Servicio> cb) {
        api.obtenerServicio(servicioId).enqueue(new Adaptador<>(cb, s -> s));
    }

    @Override
    public void listarRecibidas(ResultCallback<List<Servicio>> cb) {
        api.listarRecibidas(20).enqueue(new Adaptador<>(cb, l -> l));
    }

    @Override
    public void responder(String servicioId, boolean aceptar, ResultCallback<Servicio> cb) {
        (aceptar ? api.aceptarServicio(servicioId) : api.rechazarServicio(servicioId))
                .enqueue(new Adaptador<>(cb, s -> s));
    }

    @Override
    public void cancelarServicio(String servicioId, ResultCallback<Servicio> cb) {
        api.cancelarServicio(servicioId).enqueue(new Adaptador<>(new ResultCallback<JsonElement>() {
            @Override
            public void onExito(JsonElement ignorado) {
                obtenerServicio(servicioId, cb); // estado fresco desde el servidor
            }

            @Override
            public void onError(ApiError error) {
                cb.onError(error);
            }
        }, j -> j != null ? j : JsonNull.INSTANCE)); // 204 sin cuerpo también es éxito
    }

    /** Acepta tanto [ {...} ] como {"items": [ {...} ]} (respuestas paginadas). */
    private List<ItemCatalogo> comoLista(JsonElement json) {
        JsonArray arreglo = null;
        if (json != null && json.isJsonArray()) {
            arreglo = json.getAsJsonArray();
        } else if (json != null && json.isJsonObject()) {
            JsonObject o = json.getAsJsonObject();
            for (String k : new String[]{"items", "data", "resultados", "results"}) {
                if (o.has(k) && o.get(k).isJsonArray()) {
                    arreglo = o.getAsJsonArray(k);
                    break;
                }
            }
        }
        if (arreglo == null) throw new IllegalStateException("Formato de lista inesperado");
        return gson.fromJson(arreglo, TIPO_LISTA);
    }

    // ----------------------------------------------------------------------------------------

    private interface Transformacion<A, B> {
        B aplicar(A a);
    }

    /** Une Retrofit con ResultCallback, normalizando éxito, error HTTP y error de red. */
    private static final class Adaptador<A, B> implements Callback<A> {
        private final ResultCallback<B> cb;
        private final Transformacion<A, B> transformar;

        Adaptador(ResultCallback<B> cb, Transformacion<A, B> transformar) {
            this.cb = cb;
            this.transformar = transformar;
        }

        @Override
        public void onResponse(Call<A> call, Response<A> response) {
            if (response.isSuccessful()) {
                try {
                    B resultado = transformar.aplicar(response.body());
                    if (resultado == null) {
                        cb.onError(new ApiError(response.code(), ApiError.DESCONOCIDO, "Respuesta vacía"));
                    } else {
                        cb.onExito(resultado);
                    }
                } catch (RuntimeException e) {
                    cb.onError(new ApiError(response.code(), ApiError.DESCONOCIDO,
                            "JSON inesperado: " + e.getMessage()));
                }
                return;
            }
            String cuerpo = null;
            try {
                if (response.errorBody() != null) cuerpo = response.errorBody().string();
            } catch (IOException ignored) {
                // sin cuerpo legible: se usa solo el status
            }
            cb.onError(ApiErrorParser.parsear(response.code(), cuerpo));
        }

        @Override
        public void onFailure(Call<A> call, Throwable t) {
            cb.onError(new ApiError(ApiError.SIN_RED, ApiError.RED, t.getMessage()));
        }
    }
}
