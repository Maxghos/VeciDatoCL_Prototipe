package cl.utem.vecidatocl.data.model;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

/**
 * Ficha pública de prestador (GET /v1/prestadores y GET /v1/prestadores/{id}).
 * Por privacidad (RF09), nunca contiene telefono_e164.
 */
public class PrestadorDto {
    @SerializedName("id")
    public String id;

    @SerializedName("nombre_visible")
    public String nombreVisible;

    @SerializedName("descripcion")
    public String descripcion;

    @SerializedName("oficios")
    public List<OficioDto> oficios = new ArrayList<>();

    @SerializedName("sectores")
    public List<SectorRefDto> sectores = new ArrayList<>();

    @SerializedName("promedio")
    public Double promedio;

    @SerializedName("n_valoraciones")
    public int nValoraciones;

    @SerializedName("trabajos_registrados")
    public int trabajosRegistrados;

    @SerializedName("trabajos_confirmados")
    public int trabajosConfirmados;

    public PrestadorDto() {
    }

    public PrestadorDto(
            String id,
            String nombreVisible,
            String descripcion,
            List<OficioDto> oficios,
            List<SectorRefDto> sectores,
            Double promedio,
            int nValoraciones,
            int trabajosRegistrados,
            int trabajosConfirmados
    ) {
        this.id = id;
        this.nombreVisible = nombreVisible;
        this.descripcion = descripcion;
        this.oficios = oficios != null ? oficios : new ArrayList<>();
        this.sectores = sectores != null ? sectores : new ArrayList<>();
        this.promedio = promedio;
        this.nValoraciones = nValoraciones;
        this.trabajosRegistrados = trabajosRegistrados;
        this.trabajosConfirmados = trabajosConfirmados;
    }
}
