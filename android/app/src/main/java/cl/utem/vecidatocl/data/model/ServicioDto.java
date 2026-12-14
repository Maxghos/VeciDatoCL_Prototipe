package cl.utem.vecidatocl.data.model;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Respuesta de POST /v1/servicios, GET /v1/servicios/{id} y transiciones aceptar/rechazar.
 */
public class ServicioDto {
    @SerializedName("id")
    public String id;

    @SerializedName("cliente_id")
    public String clienteId;

    @SerializedName("prestador_id")
    public String prestadorId;

    @SerializedName("prestador_nombre")
    public String prestadorNombre;

    @SerializedName("oficio_id")
    public int oficioId;

    @SerializedName("oficio_codigo")
    public String oficioCodigo;

    @SerializedName("oficio_nombre")
    public String oficioNombre;

    @SerializedName("sector_id")
    public int sectorId;

    @SerializedName("sector_nombre")
    public String sectorNombre;

    @SerializedName("descripcion")
    public String descripcion;

    @SerializedName("estado_servicio")
    public String estadoServicio;

    @SerializedName("estado_evidencia")
    public String estadoEvidencia;

    @SerializedName("version_vigente")
    public Integer versionVigente;

    @SerializedName("publicado")
    public boolean publicado;

    @SerializedName("creado_en")
    public String creadoEn;

    @SerializedName("aceptado_en")
    public String aceptadoEn;

    // Campos adicionales en GET /v1/servicios/{id} (ServicioDetalleOut)
    @SerializedName("versiones")
    public List<Map<String, Object>> versiones = new ArrayList<>();

    @SerializedName("revisiones")
    public List<Map<String, Object>> revisiones = new ArrayList<>();

    @SerializedName("replicas")
    public List<Map<String, Object>> replicas = new ArrayList<>();

    @SerializedName("valoracion")
    public Map<String, Object> valoracion;
}
