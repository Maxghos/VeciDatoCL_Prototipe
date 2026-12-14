package cl.utem.vecidatocl.ui.servicios.data;

import android.content.Context;

/**
 * Punto ÚNICO donde el módulo de servicios lee la sesión creada por el Login (carril de Walter).
 *
 * Delega la lectura en {@link cl.utem.vecidatocl.data.session.SessionManager} y comparte las
 * mismas SharedPreferences ("vecidato_session", clave "access_token") para mantener compatibilidad
 * con DemoServiciosActivity.
 */
public final class SesionServicios {

    public static final String PREFS = "vecidato_session";
    public static final String CLAVE_TOKEN = "access_token";

    private SesionServicios() {
    }

    /** JWT del usuario actual o null si no hay sesión. */
    public static String obtenerToken(Context context) {
        String token = new cl.utem.vecidatocl.data.session.SessionManager(context).getAccessToken();
        return (token == null || token.trim().isEmpty()) ? null : token.trim();
    }

    /**
     * Solo para pruebas en modo real SIN la pantalla de Login: permite pegar un token
     * obtenido desde Postman (request "Login Cliente A") en la pantalla de laboratorio.
     */
    public static void guardarTokenManual(Context context, String token) {
        context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(CLAVE_TOKEN, token == null ? null : token.trim())
                .apply();
    }
}
