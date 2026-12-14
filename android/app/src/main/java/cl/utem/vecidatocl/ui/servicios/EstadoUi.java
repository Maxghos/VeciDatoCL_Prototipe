package cl.utem.vecidatocl.ui.servicios;

import android.content.res.ColorStateList;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import cl.utem.vecidatocl.R;
import cl.utem.vecidatocl.ui.servicios.data.EstadoServicio;

/** Apariencia del badge de estado (Acotación Figma: solicitado / aceptado / rechazado). */
public final class EstadoUi {

    private EstadoUi() {
    }

    public static void pintarBadge(TextView badge, EstadoServicio estado, String valorCrudo) {
        int fondo;
        int texto;
        switch (estado) {
            case SOLICITADO:
                fondo = R.color.servicios_solicitado_fondo;
                texto = R.color.servicios_solicitado_texto;
                break;
            case ACEPTADO:
                fondo = R.color.servicios_aceptado_fondo;
                texto = R.color.servicios_aceptado_texto;
                break;
            case RECHAZADO:
                fondo = R.color.servicios_rechazado_fondo;
                texto = R.color.servicios_rechazado_texto;
                break;
            default:
                fondo = R.color.servicios_neutro_fondo;
                texto = R.color.servicios_neutro_texto;
        }
        badge.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(badge.getContext(), fondo)));
        badge.setTextColor(ContextCompat.getColor(badge.getContext(), texto));
        String etiqueta = estado == EstadoServicio.DESCONOCIDO && valorCrudo != null ? valorCrudo : estado.etiqueta;
        badge.setText(etiqueta.toUpperCase(java.util.Locale.ROOT));
        badge.setContentDescription("Estado: " + etiqueta);
    }

    /** Frase que explica al cliente qué significa el estado actual. */
    public static String explicacion(EstadoServicio estado) {
        switch (estado) {
            case SOLICITADO:
                return "Tu solicitud fue enviada. Esperando la respuesta del prestador…";
            case ACEPTADO:
                return "¡El prestador aceptó tu solicitud! Se pondrá en contacto para coordinar.";
            case RECHAZADO:
                return "El prestador no puede tomar este trabajo. Puedes buscar otro prestador.";
            case CANCELADO:
                return "Cancelaste esta solicitud.";
            default:
                return "Estado no reconocido por esta versión de la app.";
        }
    }
}
