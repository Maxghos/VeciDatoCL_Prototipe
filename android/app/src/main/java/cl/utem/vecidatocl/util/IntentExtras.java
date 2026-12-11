package cl.utem.vecidatocl.util;

/**
 * Contrato congelado de extras de Intent entre pantallas (Commit 0).
 * Envía: PerfilPrestadorActivity (Walter) -> Recibe: CrearServicioActivity (Ian).
 * Garantiza el cumplimiento de la FK compuesta oficio_del_prestador en schema.sql.
 */
public final class IntentExtras {
    private IntentExtras() {
    }

    public static final String EXTRA_PRESTADOR_ID = "EXTRA_PRESTADOR_ID";
    public static final String EXTRA_PRESTADOR_NOMBRE = "EXTRA_PRESTADOR_NOMBRE";
    public static final String EXTRA_OFICIO_ID = "EXTRA_OFICIO_ID";
    public static final String EXTRA_SECTOR_ID = "EXTRA_SECTOR_ID";
    public static final String EXTRA_SERVICIO_ID = "EXTRA_SERVICIO_ID";

    // Extras opcionales internos del carril catálogo -> perfil para heredar el filtro activo
    public static final String EXTRA_FILTRO_OFICIO_ID = "EXTRA_FILTRO_OFICIO_ID";
    public static final String EXTRA_FILTRO_SECTOR_ID = "EXTRA_FILTRO_SECTOR_ID";
}
