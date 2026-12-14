package cl.utem.vecidatocl.data.model;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

/**
 * Respuesta paginada de GET /v1/prestadores.
 */
public class PrestadoresPageDto {
    @SerializedName("items")
    public List<PrestadorDto> items = new ArrayList<>();

    @SerializedName("page")
    public int page;

    @SerializedName("size")
    public int size;

    @SerializedName("total")
    public int total;

    public PrestadoresPageDto() {
    }

    public PrestadoresPageDto(List<PrestadorDto> items, int page, int size, int total) {
        this.items = items != null ? items : new ArrayList<>();
        this.page = page;
        this.size = size;
        this.total = total;
    }
}
