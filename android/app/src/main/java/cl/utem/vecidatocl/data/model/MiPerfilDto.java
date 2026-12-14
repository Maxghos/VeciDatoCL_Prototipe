package cl.utem.vecidatocl.data.model;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Perfil propio del prestador (GET/PUT /v1/perfil/prestador). */
public class MiPerfilDto {
    @SerializedName("nombre_visible")
    public String nombreVisible;

    /** Privado: solo lo ve su dueño. Formato +569XXXXXXXX o null. */
    @SerializedName("telefono")
    public String telefono;

    @SerializedName("descripcion")
    public String descripcion;

    @SerializedName("oficio_ids")
    public List<Integer> oficioIds;

    @SerializedName("sector_ids")
    public List<Integer> sectorIds;
}
