package cl.utem.vecidatocl.data.model;

import com.google.gson.annotations.SerializedName;

/**
 * Sector de cobertura en Puente Alto (GET /v1/sectores).
 */
public class SectorDto {
    @SerializedName("id")
    public int id;

    @SerializedName("nombre")
    public String nombre;

    @SerializedName("comuna")
    public String comuna;

    public SectorDto() {
    }

    public SectorDto(int id, String nombre, String comuna) {
        this.id = id;
        this.nombre = nombre;
        this.comuna = comuna;
    }

    @Override
    public String toString() {
        return nombre != null ? nombre : "";
    }
}
