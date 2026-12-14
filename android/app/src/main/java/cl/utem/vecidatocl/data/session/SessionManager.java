package cl.utem.vecidatocl.data.session;

import android.content.Context;
import android.content.SharedPreferences;

import cl.utem.vecidatocl.data.model.LoginResponse;
import cl.utem.vecidatocl.data.network.ApiClient;
import cl.utem.vecidatocl.ui.servicios.data.JwtUtil;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosLocales;

/**
 * Gestión local de la sesión JWT (access_token, user_id, rol y nombre_visible).
 */
public class SessionManager {
    private static final String PREFS_NAME = "vecidato_session";
    private static final String KEY_ACCESS_TOKEN = "access_token";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_ROL = "rol";
    private static final String KEY_NOMBRE_VISIBLE = "nombre_visible";

    private final Context appContext;
    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        this.appContext = context.getApplicationContext();
        this.prefs = this.appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void saveSession(LoginResponse response) {
        if (response == null) {
            return;
        }
        prefs.edit()
                .putString(KEY_ACCESS_TOKEN, response.accessToken)
                .putString(KEY_USER_ID, response.userId)
                .putString(KEY_ROL, response.rol)
                .putString(KEY_NOMBRE_VISIBLE, response.nombreVisible)
                .apply();
    }

    public void guardarNombre(String nombreVisible) {
        prefs.edit().putString(KEY_NOMBRE_VISIBLE, nombreVisible).apply();
    }

    public String getAccessToken() {
        return prefs.getString(KEY_ACCESS_TOKEN, null);
    }

    public String getUserId() {
        return prefs.getString(KEY_USER_ID, null);
    }

    public String getRol() {
        return prefs.getString(KEY_ROL, null);
    }

    public String getNombreVisible() {
        return prefs.getString(KEY_NOMBRE_VISIBLE, "");
    }

    public boolean isLoggedIn() {
        String token = getAccessToken();
        if (token == null || token.trim().isEmpty()) {
            return false;
        }
        String trimmed = token.trim();
        if (!ApiClient.isMockOrTestMode()) {
            long ahoraSeg = System.currentTimeMillis() / 1000L;
            if (trimmed.startsWith("mock.jwt.") || !JwtUtil.esJwtRealVigente(trimmed, ahoraSeg)) {
                clearSessionAndLocalData();
                return false;
            }
        }
        return true;
    }

    public void clearSession() {
        prefs.edit().clear().apply();
    }

    public void clearSessionAndLocalData() {
        clearSession();
        ServiciosLocales.borrarTodo(appContext);
    }
}
