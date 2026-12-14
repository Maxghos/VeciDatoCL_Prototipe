package cl.utem.vecidatocl.ui.servicios.data;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Formatea las fechas UTC que entrega el servidor (ISO-8601).
 * Mostramos la hora UTC exacta (la que quedó en Supabase) y su equivalente en hora de Chile.
 */
public final class FormatoFecha {

    public static final ZoneId ZONA_CHILE = ZoneId.of("America/Santiago");
    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private FormatoFecha() {
    }

    /** "2026-12-14T15:04:05Z" -> "14/12/2026 15:04:05 UTC". Si no se puede leer, devuelve el texto original. */
    public static String comoUtc(String iso) {
        Instant i = parsear(iso);
        if (i == null) return iso == null ? "—" : iso;
        return FORMATO.format(i.atZone(ZoneOffset.UTC)) + " UTC";
    }

    /** Misma fecha en hora local de Chile, p. ej. "14/12/2026 12:04:05 (hora Chile)". */
    public static String comoHoraChile(String iso) {
        Instant i = parsear(iso);
        if (i == null) return "—";
        return FORMATO.format(i.atZone(ZONA_CHILE)) + " (hora Chile)";
    }

    /**
     * Acepta "…Z", "…+00:00" (Supabase/PostgreSQL) y también fechas sin zona,
     * que se interpretan como UTC porque así las guarda el servidor.
     */
    public static Instant parsear(String iso) {
        if (iso == null || iso.trim().isEmpty()) return null;
        String t = iso.trim().replace(' ', 'T');
        if (t.matches(".*T[0-9:.]+[+-]\\d{2}$")) t = t + ":00"; // PostgreSQL a veces escribe "+00" sin minutos
        try {
            return OffsetDateTime.parse(t).toInstant();
        } catch (DateTimeParseException ignored) {
            // sigue abajo
        }
        try {
            return LocalDateTime.parse(t).toInstant(ZoneOffset.UTC);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
