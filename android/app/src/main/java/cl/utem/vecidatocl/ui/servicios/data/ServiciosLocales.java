package cl.utem.vecidatocl.ui.servicios.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Recuerda en el teléfono los servicios creados desde esta app (id + datos para la lista).
 * La API mínima no tiene "GET /v1/servicios" (listar), así que "Mis servicios" se arma con
 * estos ids y luego cada detalle se consulta a la API con GET /v1/servicios/{id}.
 */
public final class ServiciosLocales {

    private static final String PREFS = "vecidato_servicios";
    private static final String CLAVE = "mis_servicios";
    private static final int MAXIMO = 30;

    /** Entrada guardada localmente. */
    public static final class Entrada {
        public String servicioId;
        public String prestadorNombre;
        public String oficioNombre;
        public String estado;
        public String creadoEn;
    }

    private ServiciosLocales() {
    }

    public static synchronized List<Entrada> listar(Context c) {
        String json = prefs(c).getString(CLAVE, "[]");
        try {
            List<Entrada> l = new Gson().fromJson(json, new TypeToken<List<Entrada>>() { }.getType());
            return l != null ? l : new ArrayList<>();
        } catch (RuntimeException e) {
            return new ArrayList<>();
        }
    }

    /** Inserta o actualiza (por id) dejando lo más reciente primero. */
    public static synchronized void guardar(Context c, Servicio s, String prestadorNombreRespaldo) {
        if (s == null || s.id == null) return;
        List<Entrada> lista = listar(c);
        Entrada previa = null;
        int posicion = 0; // nuevo: arriba de todo
        for (int i = 0; i < lista.size(); i++) {
            if (Objects.equals(s.id, lista.get(i).servicioId)) {
                previa = lista.remove(i);
                posicion = i; // actualización: conserva su lugar en la lista
                break;
            }
        }
        Entrada e = new Entrada();
        e.servicioId = s.id;
        e.prestadorNombre = primero(s.prestadorNombre, prestadorNombreRespaldo,
                previa != null ? previa.prestadorNombre : null);
        e.oficioNombre = primero(s.oficioNombre, previa != null ? previa.oficioNombre : null);
        e.estado = s.estado;
        e.creadoEn = primero(s.creadoEn, previa != null ? previa.creadoEn : null);
        lista.add(posicion, e);
        while (lista.size() > MAXIMO) lista.remove(lista.size() - 1);
        prefs(c).edit().putString(CLAVE, new Gson().toJson(lista)).apply();
    }

    /** Nombre del prestador recordado para un servicio (si la API no lo envía). */
    public static synchronized String nombrePrestador(Context c, String servicioId) {
        if (servicioId == null) return null;
        for (Entrada e : listar(c)) {
            if (e != null && Objects.equals(e.servicioId, servicioId)) return e.prestadorNombre;
        }
        return null;
    }

    /** Quita un servicio específico de la lista local (p. ej. si el servidor responde 404). */
    public static synchronized void eliminar(Context c, String servicioId) {
        if (servicioId == null) return;
        List<Entrada> lista = listar(c);
        boolean cambio = false;
        for (int i = lista.size() - 1; i >= 0; i--) {
            if (lista.get(i) != null && Objects.equals(lista.get(i).servicioId, servicioId)) {
                lista.remove(i);
                cambio = true;
            }
        }
        if (cambio) {
            prefs(c).edit().putString(CLAVE, new Gson().toJson(lista)).apply();
        }
    }

    public static synchronized void borrarTodo(Context c) {
        prefs(c).edit().remove(CLAVE).apply();
    }

    private static String primero(String... valores) {
        for (String v : valores) {
            if (v != null && !v.isEmpty()) return v;
        }
        return null;
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
