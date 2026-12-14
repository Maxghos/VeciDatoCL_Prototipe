package cl.utem.vecidatocl.ui.servicios.data;

import com.google.gson.annotations.SerializedName;

/**
 * Cuerpo de POST /v1/servicios (contrato: prestador_id UUID, oficio_id int, sector_id int, descripcion).
 *
 * IMPORTANTE (caso E02): NO se envía cliente_id. El backend toma siempre el actor
 * desde el JWT y responde 403 PROHIBIDO si alguien intenta enviar un cliente_id ajeno.
 */
public class CrearServicioRequest {

    @SerializedName("prestador_id")
    public final String prestadorId;

    @SerializedName("oficio_id")
    public final Integer oficioId;

    @SerializedName("sector_id")
    public final Integer sectorId;

    @SerializedName("descripcion")
    public final String descripcion;

    public CrearServicioRequest(String prestadorId, Integer oficioId, Integer sectorId, String descripcion) {
        this.prestadorId = prestadorId;
        this.oficioId = oficioId;
        this.sectorId = sectorId;
        this.descripcion = descripcion;
    }
}
