package cl.utem.vecidatocl.data.model;

import com.google.gson.annotations.SerializedName;

/**
 * Cuerpo de POST /v1/servicios/{id}/revisiones.
 */
public class CrearRevisionRequest {
    @SerializedName("tipo")
    public String tipo;

    @SerializedName("version")
    public int version;

    @SerializedName("texto")
    public String texto;

    public CrearRevisionRequest(String tipo, int version, String texto) {
        this.tipo = tipo;
        this.version = version;
        this.texto = texto;
    }
}
