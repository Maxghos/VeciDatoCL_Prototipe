package cl.utem.vecidatocl.data.model;

import com.google.gson.annotations.SerializedName;

/**
 * Referencia compacta de sector dentro de PrestadorDto (SectorRefOut).
 */
public class SectorRefDto {
    @SerializedName("id")
    public int id;

    @SerializedName("nombre")
    public String nombre;

    public SectorRefDto() {
    }

    public SectorRefDto(int id, String nombre) {
        this.id = id;
        this.nombre = nombre;
    }

    @Override
    public String toString() {
        return nombre != null ? nombre : "";
    }
}
