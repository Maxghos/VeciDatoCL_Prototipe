package cl.utem.vecidatocl.data.network;

import java.util.List;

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
import cl.utem.vecidatocl.data.model.ServicioDto;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * Contrato congelado Retrofit de las 9 rutas mínimas de la demo TT1.
 * Alineado 1:1 con backend/contracts/api_demo.md y backend/app/schemas.py.
 */
public interface VeciDatoApi {

    // 1) Autenticación
    @POST("v1/auth/login")
    Call<LoginResponse> login(@Body LoginRequest request);

    // 2) Catálogo cerrado de 4 oficios
    @GET("v1/oficios")
    Call<List<OficioDto>> getOficios();

    // 3) Sectores de Puente Alto
    @GET("v1/sectores")
    Call<List<SectorDto>> getSectores();

    // 4) Listado público de prestadores con filtros opcionales (sin teléfono)
    @GET("v1/prestadores")
    Call<PrestadoresPageDto> getPrestadores(
            @Query("oficio") String oficio,
            @Query("sector") Integer sectorId,
            @Query("page") Integer page,
            @Query("size") Integer size
    );

    // 5) Perfil público de un prestador (sin teléfono)
    @GET("v1/prestadores/{id}")
    Call<PrestadorDto> getPrestador(@Path("id") String prestadorId);

    // 6) Crear solicitud de servicio (cliente derivado siempre del JWT)
    @POST("v1/servicios")
    Call<ServicioDto> crearServicio(
            @Header("Idempotency-Key") String idempotencyKey,
            @Body CrearServicioRequest request
    );

    // 7) Consultar detalle del servicio (solo partes asociadas o admin)
    @GET("v1/servicios/{id}")
    Call<ServicioDto> getServicio(@Path("id") String servicioId);

    // 8a) Aceptar solicitud (solo prestador asociado)
    @POST("v1/servicios/{id}/aceptar")
    Call<ServicioDto> aceptarServicio(@Path("id") String servicioId);

    // 8b) Rechazar solicitud (solo prestador asociado)
    @POST("v1/servicios/{id}/rechazar")
    Call<ServicioDto> rechazarServicio(@Path("id") String servicioId);

    // 9a) Stub de evidencias (valida 409 CONFLICTO_ESTADO en E04)
    @POST("v1/servicios/{id}/evidencias")
    Call<ResponseBody> subirEvidenciasStub(@Path("id") String servicioId);

    // 9b) Revisiones (invoca revisar() de schema.sql → 403 en E06/E07)
    @POST("v1/servicios/{id}/revisiones")
    Call<RevisionDto> crearRevision(
            @Path("id") String servicioId,
            @Body CrearRevisionRequest request
    );

    // Perfil propio del prestador
    @GET("v1/perfil/prestador")
    Call<MiPerfilDto> getMiPerfil();

    @PUT("v1/perfil/prestador")
    Call<MiPerfilDto> actualizarMiPerfil(@Body MiPerfilDto perfil);
}
