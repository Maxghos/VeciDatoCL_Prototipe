package cl.utem.vecidatocl.ui.servicios.data;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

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
        this.oficios = new ArrayList<>(oficios);
        this.sectores = new ArrayList<>(sectores);
    }

    public boolean declaraOficio(String oficioId) {
        for (ItemCatalogo o : oficios) {
            if (o.id.equals(oficioId)) return true;
        }
        return false;
    }
}
