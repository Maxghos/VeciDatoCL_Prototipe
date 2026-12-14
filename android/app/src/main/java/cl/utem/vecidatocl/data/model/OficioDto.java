package cl.utem.vecidatocl.data.model;

import com.google.gson.annotations.SerializedName;

/**
 * Oficio del catálogo cerrado (carpinteria, gasfiteria, pintura, cerrajeria).
 */
public class OficioDto {
    @SerializedName("id")
    public int id;

    @SerializedName("codigo")
    public String codigo;

    @SerializedName("nombre")
    public String nombre;

    public OficioDto() {
    }

    public OficioDto(int id, String codigo, String nombre) {
        this.id = id;
        this.codigo = codigo;
        this.nombre = nombre;
    }

    @Override
    public String toString() {
        return nombre != null ? nombre : "";
    }
}
