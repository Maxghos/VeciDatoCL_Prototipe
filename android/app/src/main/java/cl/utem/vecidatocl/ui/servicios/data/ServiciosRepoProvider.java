package cl.utem.vecidatocl.ui.servicios.data;

import android.content.Context;

import cl.utem.vecidatocl.BuildConfig;

/** Elige la implementación según BuildConfig.USE_MOCK (regla anti-bloqueo del contrato). */
public final class ServiciosRepoProvider {

    /**
     * «Cancelar» es opcional en el plan y el backend de la demo no expone /cancelar (responde 404).
     * Queda apagado en ambos modos para que mock y API real se comporten igual.
     * Cambiar a true cuando Maximiliano agregue POST /v1/servicios/{id}/cancelar.
     */
    public static final boolean CANCELAR_HABILITADO = false;

    private static ServiciosRepository real;

    private ServiciosRepoProvider() {
    }

    public static synchronized ServiciosRepository get(Context context) {
        if (BuildConfig.USE_MOCK) {
            return MockServiciosRepo.getInstance();
        }
        if (real == null) {
            real = new ApiServiciosRepo(context.getApplicationContext());
        }
        return real;
    }

    public static boolean esMock() {
        return BuildConfig.USE_MOCK;
    }
}
