package cl.utem.vecidatocl.data.network;

import com.google.gson.Gson;

import cl.utem.vecidatocl.data.model.ApiErrorDto;
import okhttp3.ResponseBody;
import retrofit2.Response;

/**
 * Extrae el mensaje legible del formato ErrorResponse ({codigo, mensaje}) de FastAPI.
 */
public final class ApiErrorParser {
    private static final Gson GSON = new Gson();

    private ApiErrorParser() {
    }

    public static String parseMessage(Response<?> response, String fallback) {
        if (response == null) {
            return fallback;
        }
        ResponseBody errorBody = response.errorBody();
        if (errorBody != null) {
            try {
                String raw = errorBody.string();
                ApiErrorDto dto = GSON.fromJson(raw, ApiErrorDto.class);
                if (dto != null && dto.mensaje != null && !dto.mensaje.trim().isEmpty()) {
                    if (dto.codigo != null && !dto.codigo.trim().isEmpty()) {
                        return dto.mensaje + " (" + dto.codigo + ")";
                    }
                    return dto.mensaje;
                }
            } catch (Exception ignored) {
                // Usa fallback si el cuerpo no es JSON estándar
            }
        }
        return fallback + " (HTTP " + response.code() + ")";
    }
}
