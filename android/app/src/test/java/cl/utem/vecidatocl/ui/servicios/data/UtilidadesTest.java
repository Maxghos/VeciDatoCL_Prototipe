package cl.utem.vecidatocl.ui.servicios.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** FormatoFecha, JwtUtil y EstadoServicio. */
public class UtilidadesTest {

    @Test
    public void fechaUtc_variosFormatosDelServidor() {
        assertEquals("14/12/2026 15:04:05 UTC", FormatoFecha.comoUtc("2026-12-14T15:04:05Z"));
        assertEquals("14/12/2026 15:04:05 UTC", FormatoFecha.comoUtc("2026-12-14T15:04:05.123456+00:00"));
        assertEquals("14/12/2026 15:04:05 UTC", FormatoFecha.comoUtc("2026-12-14 15:04:05+00"));
        assertEquals("14/12/2026 15:04:05 UTC", FormatoFecha.comoUtc("2026-12-14T15:04:05")); // sin zona = UTC
        assertEquals("texto raro", FormatoFecha.comoUtc("texto raro"));
        assertEquals("—", FormatoFecha.comoUtc(null));
    }

    @Test
    public void fechaHoraChile_veranoUtcMenos3() {
        // En diciembre Chile continental usa horario de verano (UTC-3).
        assertEquals("14/12/2026 12:04:05 (hora Chile)", FormatoFecha.comoHoraChile("2026-12-14T15:04:05Z"));
    }

    private static String jwt(String payloadJson) {
        Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
        return enc.encodeToString("{\"alg\":\"HS256\"}".getBytes(StandardCharsets.UTF_8)) + "."
                + enc.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8)) + ".firma";
    }

    @Test
    public void jwt_extraeSubYVencimiento() {
        String t = jwt("{\"sub\":\"aaaa-1111\",\"exp\":1000,\"role\":\"authenticated\"}");
        assertEquals("aaaa-1111", JwtUtil.extraerSub(t));
        assertTrue(JwtUtil.estaVencido(t, 2000));
        assertFalse(JwtUtil.estaVencido(t, 100));
        assertNull(JwtUtil.extraerSub("no-es-jwt"));
        assertNull(JwtUtil.extraerSub(null));
    }

    @Test
    public void jwt_rechazaTokensMalformadosOSinExp() {
        assertTrue(JwtUtil.estaVencido(null, 100));
        assertTrue(JwtUtil.estaVencido("no-es-jwt", 100));
        assertTrue(JwtUtil.estaVencido("mock.jwt.cliente.1111", 100));
        assertTrue(JwtUtil.estaVencido("solo.dos", 100));
        assertTrue(JwtUtil.estaVencido("hdr.pay.", 100));
        assertTrue(JwtUtil.estaVencido(jwt("{\"sub\":\"aaaa-1111\"}"), 100));
        assertTrue(JwtUtil.estaVencido(jwt("{\"sub\":\"aaaa-1111\",\"exp\":\"no-num\"}"), 100));

        String vigente = jwt("{\"sub\":\"aaaa-1111\",\"exp\":5000}");
        assertTrue(JwtUtil.esJwtRealVigente(vigente, 4999));
        assertFalse(JwtUtil.esJwtRealVigente(vigente, 5000));
        assertFalse(JwtUtil.esJwtRealVigente("mock.jwt.cliente.1111", 100));
        assertFalse(JwtUtil.esJwtRealVigente(jwt("{\"sub\":\"aaaa-1111\"}"), 100));
    }

    @Test
    public void estado_desdeApi() {
        assertEquals(EstadoServicio.ACEPTADO, EstadoServicio.desdeApi(" Aceptado "));
        assertEquals(EstadoServicio.DESCONOCIDO, EstadoServicio.desdeApi("en_curso"));
        assertEquals(EstadoServicio.DESCONOCIDO, EstadoServicio.desdeApi(null));
        assertTrue(EstadoServicio.SOLICITADO.permiteCancelar());
        assertFalse(EstadoServicio.ACEPTADO.permiteCancelar());
    }
}
