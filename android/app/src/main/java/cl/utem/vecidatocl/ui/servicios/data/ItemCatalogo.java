package cl.utem.vecidatocl.ui.servicios.data;

import com.google.gson.annotations.SerializedName;

/**
 * Oficio ({id, codigo, nombre}) o sector ({id, nombre[, comuna]}) del catálogo.
 * El id es entero en la API; se guarda como texto y se convierte al enviar.
 */
public class ItemCatalogo {

    @SerializedName("id")
    public String id;

    /** Solo oficios: carpinteria, gasfiteria, pintura, cerrajeria. */
    @SerializedName("codigo")
    public String codigo;

    @SerializedName("nombre")
    public String nombre;

    public ItemCatalogo() {
    }

    public ItemCatalogo(String id, String codigo, String nombre) {
        this.id = id;
        this.codigo = codigo;
        this.nombre = nombre;
    }

    /** El desplegable (AutoCompleteTextView) muestra este texto. */
    @Override
    public String toString() {
        return nombre != null ? nombre : String.valueOf(id);
    }
}
