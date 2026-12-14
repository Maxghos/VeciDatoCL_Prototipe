package cl.utem.vecidatocl.data.model;

import com.google.gson.annotations.SerializedName;

/**
 * Respuesta 200 OK de POST /v1/auth/login.
 */
public class LoginResponse {
    @SerializedName("access_token")
    public String accessToken;

    @SerializedName("token_type")
    public String tokenType;

    @SerializedName("user_id")
    public String userId;

    @SerializedName("rol")
    public String rol;

    @SerializedName("nombre_visible")
    public String nombreVisible;

    public LoginResponse() {
    }

    public LoginResponse(String accessToken, String tokenType, String userId, String rol, String nombreVisible) {
        this.accessToken = accessToken;
        this.tokenType = tokenType;
        this.userId = userId;
        this.rol = rol;
        this.nombreVisible = nombreVisible;
    }
}
