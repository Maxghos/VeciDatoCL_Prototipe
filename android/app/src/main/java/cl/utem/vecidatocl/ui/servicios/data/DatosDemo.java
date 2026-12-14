package cl.utem.vecidatocl.ui.servicios.data;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Datos del modo simulado (USE_MOCK = true), alineados con MockApiService y backend/sql/seed_demo.sql:
 * 4 oficios, 12 sectores de Puente Alto y los 3 prestadores demo. Los UUID coinciden con
 * MockApiService; en modo real los IDs vienen siempre de la API y del JWT.
 */
public final class DatosDemo {

    private DatosDemo() {
    }

    public static final String CLIENTE_A_ID = "11111111-1111-4111-8111-111111111111";
    public static final String PRESTADOR_B_ID = "22222222-2222-4222-8222-222222222222";
    public static final String TERCERO_C_ID = "33333333-3333-4333-8333-333333333333";
    public static final String PRESTADOR_CARP_ID = "55555555-5555-4555-8555-555555555555";
    public static final String PRESTADOR_PINT_ID = "66666666-6666-4666-8666-666666666666";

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

    /** Diego Carpintero: carpintería; cubre Ciudad del Este, El Peñón y Las Vizcachas. */
    public static final PrestadorPublico PRESTADOR_CARP = new PrestadorPublico(
            PRESTADOR_CARP_ID, "Diego Carpintero",
            Collections.singletonList(OFICIOS.get(0)),
            Arrays.asList(SECTORES.get(3), SECTORES.get(4), SECTORES.get(1)));

    /** Elena Pintora: pintura; cubre Plaza de Puente Alto, Bajos de Mena y Gabriela. */
    public static final PrestadorPublico PRESTADOR_PINT = new PrestadorPublico(
            PRESTADOR_PINT_ID, "Elena Pintora",
            Collections.singletonList(OFICIOS.get(2)),
            Arrays.asList(SECTORES.get(0), SECTORES.get(2), SECTORES.get(7)));

    /** Cambios que Prestador B guardó en su perfil (modo mock). */
    private static volatile PrestadorPublico prestadorBEditado;

    public static void publicarPrestadorB(PrestadorPublico editado) {
        prestadorBEditado = editado;
    }

    /** Perfil simulado para cualquier id, alineado con MockApiService y seed_demo.sql. */
    public static PrestadorPublico prestador(String id) {
        if (PRESTADOR_B_ID.equalsIgnoreCase(id)) {
            PrestadorPublico editado = prestadorBEditado;
            return editado != null ? editado : PRESTADOR_B;
        }
        if (PRESTADOR_CARP_ID.equalsIgnoreCase(id)) return PRESTADOR_CARP;
        if (PRESTADOR_PINT_ID.equalsIgnoreCase(id)) return PRESTADOR_PINT;
        return new PrestadorPublico(id, null, OFICIOS, SECTORES);
    }

    public static String nombreDe(List<ItemCatalogo> lista, String id) {
        if (lista == null || id == null) return null;
        for (ItemCatalogo i : lista) {
            if (i != null && Objects.equals(i.id, id)) return i.nombre;
        }
        return null;
    }

    private static ItemCatalogo sector(String id, String nombre) {
        return new ItemCatalogo(id, null, nombre);
    }
}
