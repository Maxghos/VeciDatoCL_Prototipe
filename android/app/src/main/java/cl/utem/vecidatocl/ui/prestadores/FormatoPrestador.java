package cl.utem.vecidatocl.ui.prestadores;

import java.util.List;
import java.util.Locale;

import cl.utem.vecidatocl.data.model.OficioDto;

/** Textos que comparten la tarjeta del catálogo y el perfil. */
final class FormatoPrestador {

    static String iniciales(String nombre) {
        String[] partes = nombre.trim().split("\\s+");
        if (partes.length == 0 || partes[0].isEmpty()) {
            return "VD";
        }
        if (partes.length == 1) {
            return partes[0].substring(0, Math.min(2, partes[0].length())).toUpperCase(Locale.ROOT);
        }
        return ("" + partes[0].charAt(0) + partes[1].charAt(0)).toUpperCase(Locale.ROOT);
    }

    static String oficios(List<OficioDto> lista) {
        if (lista == null || lista.isEmpty()) {
            return "Oficio domiciliario";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lista.size(); i++) {
            if (i > 0) sb.append(" · ");
            sb.append(lista.get(i).nombre);
        }
        return sb.toString();
    }

    private FormatoPrestador() {
    }
}
