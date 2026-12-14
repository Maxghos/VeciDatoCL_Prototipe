package cl.utem.vecidatocl.ui.servicios.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * Rutas del contrato congelado que consume el módulo de servicios.
 * El header Authorization: Bearer &lt;jwt&gt; lo agrega un interceptor en {@link ApiServiciosRepo}.
 */
public interface ServiciosApi {

    /**
     * Solo para el laboratorio del carril 3 (antes del ensamble con el Login de Walter).
     * Respuesta: {access_token, token_type, user_id, rol, nombre_visible}.
     */
    @POST("v1/auth/login")
    Call<JsonObject> login(@Body JsonObject credenciales);

    /** Perfil público (sin teléfono) con oficios[] y sectores[] declarados. */
    @GET("v1/prestadores/{id}")
    Call<PrestadorPublico> obtenerPrestador(@Path("id") String prestadorId);

    /** Puede venir como arreglo [...] o como {"items": [...]}; el repo acepta ambos. */
    @GET("v1/oficios")
    Call<JsonElement> listarOficios();

    @GET("v1/sectores")
    Call<JsonElement> listarSectores();

    @POST("v1/servicios")
    Call<Servicio> crearServicio(@Header("Idempotency-Key") String idempotencyKey,
                                 @Body CrearServicioRequest body);

    @GET("v1/servicios")
    Call<List<Servicio>> listarRecibidas(@Query("size") int size);

    @POST("v1/servicios/{id}/aceptar")
    Call<Servicio> aceptarServicio(@Path("id") String servicioId);

    @POST("v1/servicios/{id}/rechazar")
    Call<Servicio> rechazarServicio(@Path("id") String servicioId);

    @GET("v1/servicios/{id}")
    Call<Servicio> obtenerServicio(@Path("id") String servicioId);

    /**
     * Aún no existe en el backend de la demo (responde 404). Se deja declarada para TT2;
     * el cuerpo de la respuesta se ignora y tras cancelar se vuelve a leer el servicio con GET.
     */
    @POST("v1/servicios/{id}/cancelar")
    Call<JsonElement> cancelarServicio(@Path("id") String servicioId);
}
