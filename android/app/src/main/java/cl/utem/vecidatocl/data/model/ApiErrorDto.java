package cl.utem.vecidatocl.data.model;

import com.google.gson.annotations.SerializedName;

/**
 * Formato estándar de error de FastAPI (backend/app/errors.py → ErrorResponse).
 */
public class ApiErrorDto {
    @SerializedName("codigo")
    public String codigo;

    @SerializedName("mensaje")
    public String mensaje;
}
