package cl.utem.vecidatocl.data.network;

import android.content.Context;

import java.util.concurrent.TimeUnit;

import cl.utem.vecidatocl.BuildConfig;
import cl.utem.vecidatocl.data.session.SessionManager;
import cl.utem.vecidatocl.mock.MockApiService;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Proveedor centralizado de VeciDatoApi.
 * Si BuildConfig.USE_MOCK == true devuelve MockApiService en memoria (sin esperar al servidor).
 * Si BuildConfig.USE_MOCK == false conecta vía Retrofit a BuildConfig.API_BASE_URL (10.0.2.2:8000)
 * adjuntando automáticamente Authorization: Bearer <JWT> desde SessionManager.
 */
public final class ApiClient {
    private static volatile VeciDatoApi realInstance;
    private static volatile VeciDatoApi testOverride;

    private ApiClient() {
    }

    public static void setTestOverride(VeciDatoApi override) {
        testOverride = override;
    }

    public static boolean isMockOrTestMode() {
        return BuildConfig.USE_MOCK || testOverride != null;
    }

    public static VeciDatoApi getApi(Context context) {
        if (testOverride != null) {
            return testOverride;
        }
        if (BuildConfig.USE_MOCK) {
            return MockApiService.getInstance();
        }
        if (realInstance == null) {
            synchronized (ApiClient.class) {
                if (realInstance == null) {
                    SessionManager sessionManager = new SessionManager(context);

                    HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
                    logging.redactHeader("Authorization");
                    logging.setLevel(BuildConfig.DEBUG
                            ? HttpLoggingInterceptor.Level.BASIC
                            : HttpLoggingInterceptor.Level.NONE);

                    OkHttpClient httpClient = new OkHttpClient.Builder()
                            .connectTimeout(15, TimeUnit.SECONDS)
                            .readTimeout(20, TimeUnit.SECONDS)
                            .writeTimeout(20, TimeUnit.SECONDS)
                            .addInterceptor(chain -> {
                                Request original = chain.request();
                                if (original.url().encodedPath().endsWith("/auth/login")) {
                                    return chain.proceed(original);
                                }
                                String token = sessionManager.getAccessToken();
                                if (token != null && !token.trim().isEmpty()) {
                                    Request authenticated = original.newBuilder()
                                            .header("Authorization", "Bearer " + token.trim())
                                            .build();
                                    return chain.proceed(authenticated);
                                }
                                return chain.proceed(original);
                            })
                            .addInterceptor(logging)
                            .build();

                    Retrofit retrofit = new Retrofit.Builder()
                            .baseUrl(BuildConfig.API_BASE_URL)
                            .client(httpClient)
                            .addConverterFactory(GsonConverterFactory.create())
                            .build();

                    realInstance = retrofit.create(VeciDatoApi.class);
                }
            }
        }
        return realInstance;
    }
}
