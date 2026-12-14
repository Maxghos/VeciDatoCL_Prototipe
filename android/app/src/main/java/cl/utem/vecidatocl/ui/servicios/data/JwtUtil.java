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

    /** true si el token es inválido, no tiene 3 partes, falta "exp" numérico o ya venció (con 30 s de margen). */
    public static boolean estaVencido(String jwt, long ahoraEpochSegundos) {
        Long exp = extraerExp(jwt);
        if (exp == null) {
            return true;
        }
        return exp <= ahoraEpochSegundos + 30;
    }

    /**
     * Valida que el token tenga formato JWT real de 3 partes no vacías, payload JSON con claim
     * numérico "exp" y vigencia estricta (exp > ahoraEpochSeg).
     */
    public static boolean esJwtRealVigente(String token, long ahoraEpochSeg) {
        Long exp = extraerExp(token);
        return exp != null && exp > ahoraEpochSeg;
    }

    private static Long extraerExp(String jwt) {
        if (jwt == null) {
            return null;
        }
        String trimmed = jwt.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        String[] partes = trimmed.split("\\.", -1);
        if (partes.length != 3 || partes[0].isEmpty() || partes[1].isEmpty() || partes[2].isEmpty()) {
            return null;
        }
        JsonObject payload = payload(trimmed);
        if (payload == null || !payload.has("exp") || payload.get("exp").isJsonNull()) {
            return null;
        }
        if (!payload.get("exp").isJsonPrimitive() || !payload.get("exp").getAsJsonPrimitive().isNumber()) {
            return null;
        }
        try {
            return payload.get("exp").getAsLong();
        } catch (RuntimeException e) {
            return null;
        }
    }

    static JsonObject payload(String jwt) {
        if (jwt == null) return null;
        String[] partes = jwt.trim().split("\\.", -1);
        if (partes.length != 3 || partes[0].isEmpty() || partes[1].isEmpty()) return null;
        try {
            byte[] json = Base64.getUrlDecoder().decode(partes[1]);
            com.google.gson.JsonElement parsed = JsonParser.parseString(new String(json, StandardCharsets.UTF_8));
            return parsed != null && parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
