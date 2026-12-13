package cl.utem.vecidatocl.ui.prestadores;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import cl.utem.vecidatocl.R;
import cl.utem.vecidatocl.data.model.PrestadorDto;
import cl.utem.vecidatocl.data.model.SectorRefDto;
import cl.utem.vecidatocl.databinding.ItemPrestadorBinding;

/** Tarjetas de prestadores que muestra el catálogo. */
public class PrestadorAdapter extends RecyclerView.Adapter<PrestadorAdapter.ViewHolder> {

    public interface OnPrestadorClickListener {
        void onPrestadorClick(PrestadorDto prestador);
    }

    private final List<PrestadorDto> items = new ArrayList<>();
    private final OnPrestadorClickListener listener;

    public PrestadorAdapter(OnPrestadorClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<PrestadorDto> nuevos) {
        items.clear();
        if (nuevos != null) {
            items.addAll(nuevos);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemPrestadorBinding binding = ItemPrestadorBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PrestadorDto prestador = items.get(position);
        holder.bind(prestador, listener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemPrestadorBinding binding;

        ViewHolder(ItemPrestadorBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(PrestadorDto p, OnPrestadorClickListener listener) {
            Context ctx = binding.getRoot().getContext();
            boolean ficha = FichaDemo.aplica(p.id);
            String nombre = ficha ? ctx.getString(R.string.ficha_nombre)
                    : p.nombreVisible != null ? p.nombreVisible : "Prestador";
            binding.tvNombrePrestador.setText(nombre);
            binding.tvIniciales.setText(FormatoPrestador.iniciales(nombre));
            binding.imgFoto.setVisibility(ficha ? View.VISIBLE : View.GONE);
            binding.tvDisponible.setText(ficha ? R.string.ficha_disponible : R.string.card_publicado);

            if (ficha) {
                binding.tvOficiosPrestador.setText(R.string.ficha_card_oficio);
                binding.tvValoracionPrestador.setText(R.string.ficha_recomienda);
                binding.tvCoberturaPrestador.setText(R.string.ficha_cobertura);
            } else {
                binding.tvOficiosPrestador.setText(FormatoPrestador.oficios(p.oficios));
                binding.tvValoracionPrestador.setText(p.promedio != null && p.nValoraciones > 0
                        ? String.format(Locale.forLanguageTag("es-CL"),
                                ctx.getString(R.string.card_valoracion), p.promedio, p.nValoraciones)
                        : ctx.getString(R.string.perfil_sin_valoraciones));
                binding.tvCoberturaPrestador.setText(
                        ctx.getString(R.string.card_cobertura, joinSectores(p.sectores)));
            }
            binding.tvRegistradosPrestador.setText(ctx.getString(R.string.card_registrados,
                    ficha ? FichaDemo.REGISTRADOS : p.trabajosRegistrados));
            binding.tvConfirmadosPrestador.setText(ctx.getString(R.string.card_confirmados,
                    ficha ? FichaDemo.CONFIRMADOS : p.trabajosConfirmados));

            binding.getRoot().setOnClickListener(v -> {
                if (listener != null) {
                    listener.onPrestadorClick(p);
                }
            });
        }

        private static String joinSectores(List<SectorRefDto> list) {
            if (list == null || list.isEmpty()) {
                return "Cobertura comunal";
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append(list.get(i).nombre);
            }
            return sb.toString();
        }
    }
}
