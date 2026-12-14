package cl.utem.vecidatocl.ui.servicios.data;

import com.google.gson.annotations.SerializedName;

/**
 * DTO de un servicio según el contrato congelado (backend/contracts/api_demo.md, ServicioOut):
 * POST /v1/servicios, GET /v1/servicios/{id} y POST /v1/servicios/{id}/aceptar|rechazar.
 *
 * El estado viene en "estado_servicio". Los "alternate" solo agregan tolerancia
 * (p. ej. "estado") por si el backend cambia un nombre; no reemplazan al oficial.
 * Los campos extra del detalle (versiones, revisiones, replicas, valoracion) se ignoran.
 */
public class Servicio {

    @SerializedName("id")
    public String id;

    @SerializedName(value = "estado_servicio", alternate = {"estado"})
    public String estado;

    @SerializedName("estado_evidencia")
    public String estadoEvidencia;

    @SerializedName("cliente_id")
    public String clienteId;

    @SerializedName("prestador_id")
    public String prestadorId;

    @SerializedName("prestador_nombre")
    public String prestadorNombre;

    /** Entero en la API; Gson lo lee igual como texto. */
    @SerializedName("oficio_id")
    public String oficioId;

    @SerializedName("oficio_codigo")
    public String oficioCodigo;

    @SerializedName("oficio_nombre")
    public String oficioNombre;

    @SerializedName("sector_id")
    public String sectorId;

    @SerializedName("sector_nombre")
    public String sectorNombre;

    @SerializedName("descripcion")
    public String descripcion;

    /** Fecha de creación en UTC (ISO-8601) asignada por el SERVIDOR, no por el teléfono. */
    @SerializedName(value = "creado_en", alternate = {"created_at"})
    public String creadoEn;

    /** Fecha UTC de aceptación; null mientras no se acepte. */
    @SerializedName("aceptado_en")
    public String aceptadoEn;

    public EstadoServicio getEstado() {
        return EstadoServicio.desdeApi(estado);
    }

    /** Copia defensiva: el repositorio simulado nunca entrega su objeto interno a la UI. */
    public Servicio copia() {
        Servicio s = new Servicio();
        s.id = id;
        s.estado = estado;
        s.estadoEvidencia = estadoEvidencia;
        s.clienteId = clienteId;
        s.prestadorId = prestadorId;
        s.prestadorNombre = prestadorNombre;
        s.oficioId = oficioId;
        s.oficioCodigo = oficioCodigo;
        s.oficioNombre = oficioNombre;
        s.sectorId = sectorId;
        s.sectorNombre = sectorNombre;
        s.descripcion = descripcion;
        s.creadoEn = creadoEn;
        s.aceptadoEn = aceptadoEn;
        return s;
    }
}
