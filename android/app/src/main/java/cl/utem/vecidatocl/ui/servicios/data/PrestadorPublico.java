package cl.utem.vecidatocl.ui.servicios.data;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Perfil público de GET /v1/prestadores/{id} (PrestadorItemOut, sin teléfono).
 * Se usa para que el formulario ofrezca SOLO los oficios que el prestador declara y los
 * sectores que cubre: así se cumple la FK compuesta oficio_del_prestador del schema.sql
 * y el backend no responde 422 "El prestador seleccionado no declara el oficio solicitado".
 */
public class PrestadorPublico {

    @SerializedName("id")
    public String id;

    @SerializedName("nombre_visible")
    public String nombreVisible;

    @SerializedName("oficios")
    public List<ItemCatalogo> oficios = new ArrayList<>();

    @SerializedName("sectores")
    public List<ItemCatalogo> sectores = new ArrayList<>();

    public PrestadorPublico() {
    }

    public PrestadorPublico(String id, String nombreVisible, List<ItemCatalogo> oficios, List<ItemCatalogo> sectores) {
        this.id = id;
        this.nombreVisible = nombreVisible;
        this.oficios = oficios != null ? new ArrayList<>(oficios) : new ArrayList<>();
        this.sectores = sectores != null ? new ArrayList<>(sectores) : new ArrayList<>();
    }

    public boolean declaraOficio(String oficioId) {
        if (oficioId == null || oficios == null) return false;
        for (ItemCatalogo o : oficios) {
            if (o != null && Objects.equals(o.id, oficioId)) return true;
        }
        return false;
    }
}
