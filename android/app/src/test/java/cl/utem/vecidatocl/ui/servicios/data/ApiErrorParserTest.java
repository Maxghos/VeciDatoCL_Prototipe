package cl.utem.vecidatocl.ui.servicios.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** El parser debe entender los distintos formatos de error que puede devolver FastAPI. */
public class ApiErrorParserTest {

    @Test
    public void catalogoPlano() {
        ApiError e = ApiErrorParser.parsear(409, "{\"codigo\":\"PARTES_IGUALES\",\"mensaje\":\"misma persona\"}");
        assertEquals(ApiError.PARTES_IGUALES, e.codigo);
        assertEquals("misma persona", e.detalle);
        assertEquals("No puedes solicitarte un servicio a ti mismo.", e.mensajeUsuario());
    }

    /** Cuerpos copiados de respuestas reales del backend (backend/app/errors.py). */
    @Test
    public void formatoOficial_partesIguales() {
        ApiError e = ApiErrorParser.parsear(409,
                "{\"codigo\":\"PARTES_IGUALES\",\"mensaje\":\"El cliente y el prestador deben ser cuentas distintas.\",\"detalle\":null}");
        assertEquals(ApiError.PARTES_IGUALES, e.codigo);
        assertEquals("No puedes solicitarte un servicio a ti mismo.", e.mensajeUsuario());
    }

    @Test
    public void formatoOficial_conflictoEstado_usaMensajeDelServidor() {
        ApiError e = ApiErrorParser.parsear(409,
                "{\"codigo\":\"CONFLICTO_ESTADO\",\"mensaje\":\"Transición u operación no permitida en el estado actual del recurso.\",\"detalle\":null}");
        assertEquals(ApiError.CONFLICTO_ESTADO, e.codigo);
        assertEquals("Transición u operación no permitida en el estado actual del recurso.", e.mensajeUsuario());
    }

    @Test
    public void formatoOficial_oficioNoDeclarado422() {
        ApiError e = ApiErrorParser.parsear(422,
                "{\"codigo\":\"VALIDACION\",\"mensaje\":\"El prestador seleccionado no declara el oficio solicitado.\",\"detalle\":{\"constraint\":\"oficio_del_prestador\"}}");
        assertEquals(ApiError.VALIDACION, e.codigo);
        assertEquals("Datos inválidos: El prestador seleccionado no declara el oficio solicitado.", e.mensajeUsuario());
    }

    @Test
    public void formatoOficial_validacionPydantic_listaPorCampo() {
        ApiError e = ApiErrorParser.parsear(422,
                "{\"codigo\":\"VALIDACION\",\"mensaje\":\"Error de validación en los datos de entrada.\","
                        + "\"detalle\":[{\"type\":\"string_too_short\",\"loc\":[\"body\",\"descripcion\"],"
                        + "\"msg\":\"String should have at least 3 characters\",\"input\":\"ab\"}]}");
        assertEquals("descripcion: String should have at least 3 characters", e.detalle);
    }

    @Test
    public void formatoOficial_404Prestador_y_rutaInexistente() {
        assertEquals("Prestador no encontrado o no publicado.", ApiErrorParser.parsear(404,
                "{\"codigo\":\"NO_ENCONTRADO\",\"mensaje\":\"Prestador no encontrado o no publicado.\",\"detalle\":null}")
                .mensajeUsuario());
        assertEquals("El recurso no existe o ya no está disponible.", ApiErrorParser.parsear(404,
                "{\"codigo\":\"NO_ENCONTRADO\",\"mensaje\":\"Not Found\",\"detalle\":null}").mensajeUsuario());
    }

    @Test
    public void catalogoAnidadoEnError() {
        ApiError e = ApiErrorParser.parsear(403, "{\"error\":{\"code\":\"PROHIBIDO\",\"message\":\"no\"}}");
        assertEquals(ApiError.PROHIBIDO, e.codigo);
        assertEquals("no", e.detalle);
    }

    @Test
    public void detailComoObjeto() {
        ApiError e = ApiErrorParser.parsear(409, "{\"detail\":{\"codigo\":\"PARTES_IGUALES\"}}");
        assertEquals(ApiError.PARTES_IGUALES, e.codigo);
    }

    @Test
    public void detailComoTexto_usaCodigoPorStatus() {
        ApiError e = ApiErrorParser.parsear(401, "{\"detail\":\"Not authenticated\"}");
        assertEquals(ApiError.NO_AUTENTICADO, e.codigo);
        assertEquals("Not authenticated", e.detalle);
    }

    @Test
    public void validacionPydantic422() {
        String cuerpo = "{\"detail\":[{\"loc\":[\"body\",\"descripcion\"],\"msg\":\"too short\"}]}";
        ApiError e = ApiErrorParser.parsear(422, cuerpo);
        assertEquals(ApiError.VALIDACION, e.codigo);
        assertEquals("descripcion: too short", e.detalle);
        assertTrue(e.mensajeUsuario().contains("descripcion: too short"));
    }

    @Test
    public void cuerpoNoJson_noRevienta() {
        ApiError e = ApiErrorParser.parsear(502, "<html>Bad Gateway</html>");
        assertEquals(502, e.status);
        assertTrue(e.mensajeUsuario().contains("servidor"));
    }

    @Test
    public void cuerpoVacio() {
        assertEquals(ApiError.NO_ENCONTRADO, ApiErrorParser.parsear(404, null).codigo);
    }
}
