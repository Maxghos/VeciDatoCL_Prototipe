package cl.utem.vecidatocl.ui.servicios.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Lectura (SIN verificar firma) del payload de un JWT de Supabase.
 * Solo sirve para mostrar datos en la UI; la verificación real la hace siempre el backend.
 */
public final class JwtUtil {

    private JwtUtil() {
    }

    /** Devuelve el claim "sub" (id del usuario en Supabase Auth) o null si el token es inválido. */
    public static String extraerSub(String jwt) {
        JsonObject payload = payload(jwt);
        if (payload == null || !payload.has("sub") || payload.get("sub").isJsonNull()) return null;
        return payload.get("sub").getAsString();
    }

    /** true si el token tiene "exp" y ya venció (con 30 s de margen). */
    public static boolean estaVencido(String jwt, long ahoraEpochSegundos) {
        JsonObject payload = payload(jwt);
        if (payload == null || !payload.has("exp")) return false;
        return payload.get("exp").getAsLong() <= ahoraEpochSegundos + 30;
    }

    static JsonObject payload(String jwt) {
        if (jwt == null) return null;
        String[] partes = jwt.split("\\.");
        if (partes.length < 2) return null;
        try {
            byte[] json = Base64.getUrlDecoder().decode(partes[1]);
            return JsonParser.parseString(new String(json, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (RuntimeException e) {
            return null;
        }
    }
}
