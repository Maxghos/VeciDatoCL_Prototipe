package cl.utem.vecidatocl.ui.servicios;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import cl.utem.vecidatocl.databinding.ItemMiServicioBinding;
import cl.utem.vecidatocl.ui.servicios.data.EstadoServicio;
import cl.utem.vecidatocl.ui.servicios.data.FormatoFecha;
import cl.utem.vecidatocl.ui.servicios.data.ServiciosLocales;

/** Filas de «Mis servicios»: prestador, oficio, fecha UTC y badge de estado. */
public class MisServiciosAdapter extends RecyclerView.Adapter<MisServiciosAdapter.Fila> {

    public interface AlTocar {
        void abrir(ServiciosLocales.Entrada entrada);
    }

    private final List<ServiciosLocales.Entrada> items = new ArrayList<>();
    private final AlTocar alTocar;

    public MisServiciosAdapter(AlTocar alTocar) {
        this.alTocar = alTocar;
    }

    public void setItems(List<ServiciosLocales.Entrada> nuevos) {
        items.clear();
        items.addAll(nuevos);
        notifyDataSetChanged(); // lista corta (máx. 30): no justifica DiffUtil
    }

    @NonNull
    @Override
    public Fila onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Fila(ItemMiServicioBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Fila h, int position) {
        ServiciosLocales.Entrada e = items.get(position);
        h.b.txtPrestador.setText(e.prestadorNombre != null ? e.prestadorNombre : "Prestador");
        h.b.txtOficio.setText(e.oficioNombre != null ? e.oficioNombre : "Servicio");
        h.b.txtFecha.setText(FormatoFecha.comoUtc(e.creadoEn));
        EstadoUi.pintarBadge(h.b.badgeEstado, EstadoServicio.desdeApi(e.estado), e.estado);
        h.itemView.setOnClickListener(v -> alTocar.abrir(e));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class Fila extends RecyclerView.ViewHolder {
        final ItemMiServicioBinding b;

        Fila(ItemMiServicioBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
