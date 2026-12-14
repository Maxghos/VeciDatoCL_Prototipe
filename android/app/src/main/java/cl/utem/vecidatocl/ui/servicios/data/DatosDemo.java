package cl.utem.vecidatocl.ui.servicios.data;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Datos del modo simulado (USE_MOCK = true), copiados de backend/sql/seed_demo.sql:
 * 4 oficios, 12 sectores de Puente Alto y las cuentas demo. Los UUID son ficticios:
 * en modo real los IDs vienen siempre de la API y del JWT.
 */
public final class DatosDemo {

    private DatosDemo() {
    }

    public static final String CLIENTE_A_ID = "aaaaaaaa-0000-4000-8000-00000000000a";
    public static final String PRESTADOR_B_ID = "bbbbbbbb-0000-4000-8000-00000000000b";
    public static final String TERCERO_C_ID = "cccccccc-0000-4000-8000-00000000000c";

    public static final String PRESTADOR_B_NOMBRE = "Bruno Gasfiter";

    /** Se usan cuando CrearServicioActivity se abre sola, sin los extras del Perfil de Walter. */
    public static final String PRESTADOR_POR_DEFECTO_ID = PRESTADOR_B_ID;
    public static final String PRESTADOR_POR_DEFECTO_NOMBRE = PRESTADOR_B_NOMBRE;

    public static final List<ItemCatalogo> OFICIOS = Collections.unmodifiableList(Arrays.asList(
            new ItemCatalogo("1", "carpinteria", "Carpintería"),
            new ItemCatalogo("2", "gasfiteria", "Gasfitería sanitaria"),
            new ItemCatalogo("3", "pintura", "Pintura"),
            new ItemCatalogo("4", "cerrajeria", "Cerrajería")
    ));

    public static final List<ItemCatalogo> SECTORES = Collections.unmodifiableList(Arrays.asList(
            sector("1", "Plaza de Puente Alto"),
            sector("2", "Las Vizcachas"),
            sector("3", "Bajos de Mena"),
            sector("4", "Ciudad del Este"),
            sector("5", "El Peñón"),
            sector("6", "Sótero del Río"),
            sector("7", "Casas Viejas"),
            sector("8", "Gabriela"),
            sector("9", "San Carlos"),
            sector("10", "Parque San Francisco"),
            sector("11", "Nocedal"),
            sector("12", "Los Toros")
    ));

    /** Prestador B del seed: gasfitería + cerrajería; cubre Plaza de Puente Alto, Las Vizcachas y Sótero del Río. */
    public static final PrestadorPublico PRESTADOR_B = new PrestadorPublico(
            PRESTADOR_B_ID, PRESTADOR_B_NOMBRE,
            Arrays.asList(OFICIOS.get(1), OFICIOS.get(3)),
            Arrays.asList(SECTORES.get(0), SECTORES.get(1), SECTORES.get(5)));

    /**
     * Perfil simulado para cualquier id. Prestador B usa sus datos reales del seed; otro id
     * (p. ej. el que envíe el mock de Walter) recibe todos los oficios y sectores.
     */
    public static PrestadorPublico prestador(String id) {
        if (PRESTADOR_B_ID.equals(id)) return PRESTADOR_B;
        return new PrestadorPublico(id, null, OFICIOS, SECTORES);
    }

    public static String nombreDe(List<ItemCatalogo> lista, String id) {
        for (ItemCatalogo i : lista) {
            if (i.id.equals(id)) return i.nombre;
        }
        return null;
    }

    private static ItemCatalogo sector(String id, String nombre) {
        return new ItemCatalogo(id, null, nombre);
    }
}
