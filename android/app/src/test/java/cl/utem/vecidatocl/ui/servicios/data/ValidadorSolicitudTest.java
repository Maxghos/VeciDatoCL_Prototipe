package cl.utem.vecidatocl.ui.servicios.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ValidadorSolicitudTest {

    private static String repetir(char c, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(c);
        return sb.toString();
    }

    @Test
    public void limitesDeDescripcion_3a500() {
        assertNotNull(ValidadorSolicitud.validarDescripcion(null));
        assertNotNull(ValidadorSolicitud.validarDescripcion("ab"));
        assertNotNull(ValidadorSolicitud.validarDescripcion("   ab   ")); // espacios no cuentan
        assertNull(ValidadorSolicitud.validarDescripcion("abc"));
        assertNull(ValidadorSolicitud.validarDescripcion(repetir('x', 500)));
        assertNotNull(ValidadorSolicitud.validarDescripcion(repetir('x', 501)));
    }

    @Test
    public void camposObligatorios() {
        ValidadorSolicitud.Resultado r = ValidadorSolicitud.validar(null, "", " ", "texto ok");
        assertFalse(r.esValido());
        assertNotNull(r.errorPrestador);
        assertNotNull(r.errorOficio);
        assertNotNull(r.errorSector);
        assertNull(r.errorDescripcion);
    }

    @Test
    public void idsDeOficioYSector_debenSerEnterosPositivos() {
        assertEquals(Integer.valueOf(2), ValidadorSolicitud.aEntero(" 2 "));
        assertNull(ValidadorSolicitud.aEntero("0"));
        assertNull(ValidadorSolicitud.aEntero("gasfiteria"));
        assertNull(ValidadorSolicitud.aEntero(null));
        assertFalse(ValidadorSolicitud.validar("uuid", "abc", "1", "texto ok").esValido());
    }

    @Test
    public void solicitudCompleta_esValida() {
        assertTrue(ValidadorSolicitud.validar("uuid", "1", "2", "Cambiar enchufe").esValido());
    }
}
