package cl.utem.vecidatocl.ui.prestadores;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import cl.utem.vecidatocl.data.model.OficioDto;
import cl.utem.vecidatocl.data.model.PrestadorDto;
import cl.utem.vecidatocl.data.model.SectorRefDto;
import cl.utem.vecidatocl.databinding.ItemPrestadorBinding;

/**
 * Adaptador de tarjetas públicas de prestadores en CatalogoActivity (Bloque A2).
 */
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
            String nombre = p.nombreVisible != null ? p.nombreVisible : "Prestador";
            binding.tvNombrePrestador.setText(nombre);
            binding.tvIniciales.setText(extractInitials(nombre));
            binding.tvOficiosPrestador.setText(joinOficios(p.oficios));
            binding.tvDescripcionPrestador.setText(
                    p.descripcion != null && !p.descripcion.trim().isEmpty()
                            ? p.descripcion
                            : "Prestador publicado en VeciDatoCL."
            );

            String metricas = String.format(
                    Locale.forLanguageTag("es-CL"),
                    "%d trabajos registrados · %d confirmados",
                    p.trabajosRegistrados,
                    p.trabajosConfirmados
            );
            if (p.promedio != null && p.nValoraciones > 0) {
                metricas = String.format(
                        Locale.forLanguageTag("es-CL"),
                        "★ %.1f (%d)  ·  %s",
                        p.promedio,
                        p.nValoraciones,
                        metricas
                );
            }
            binding.tvMetricasPrestador.setText(metricas);
            binding.tvCoberturaPrestador.setText("Puente Alto: " + joinSectores(p.sectores));

            binding.getRoot().setOnClickListener(v -> {
                if (listener != null) {
                    listener.onPrestadorClick(p);
                }
            });
        }

        private static String extractInitials(String name) {
            String[] parts = name.trim().split("\\s+");
            if (parts.length == 0 || parts[0].isEmpty()) {
                return "VD";
            }
            if (parts.length == 1) {
                return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
            }
            return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase(Locale.ROOT);
        }

        private static String joinOficios(List<OficioDto> list) {
            if (list == null || list.isEmpty()) {
                return "Oficio domiciliario";
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) sb.append(" · ");
                sb.append(list.get(i).nombre);
            }
            return sb.toString();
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
