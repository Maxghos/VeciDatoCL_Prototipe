package cl.utem.vecidatocl.data.model;

import com.google.gson.annotations.SerializedName;

/**
 * Respuesta de POST /v1/servicios/{id}/revisiones.
 */
public class RevisionDto {
    @SerializedName("id")
    public String id;

    @SerializedName("servicio_id")
    public String servicioId;

    @SerializedName("version")
    public int version;

    @SerializedName("tipo")
    public String tipo;

    @SerializedName("estado_evidencia")
    public String estadoEvidencia;
}
