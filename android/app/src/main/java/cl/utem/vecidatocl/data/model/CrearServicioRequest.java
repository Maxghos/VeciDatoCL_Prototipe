package cl.utem.vecidatocl.data.model;

import com.google.gson.annotations.SerializedName;

/**
 * Cuerpo de POST /v1/servicios (actor cliente derivado siempre del JWT).
 */
public class CrearServicioRequest {
    @SerializedName("prestador_id")
    public String prestadorId;

    @SerializedName("oficio_id")
    public int oficioId;

    @SerializedName("sector_id")
    public int sectorId;

    @SerializedName("descripcion")
    public String descripcion;

    public CrearServicioRequest(String prestadorId, int oficioId, int sectorId, String descripcion) {
        this.prestadorId = prestadorId;
        this.oficioId = oficioId;
        this.sectorId = sectorId;
        this.descripcion = descripcion;
    }
}
