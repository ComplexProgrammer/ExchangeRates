package exchangerates.complexprogrammer.uz.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.shape.ShapeAppearanceModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import exchangerates.complexprogrammer.uz.R;
import exchangerates.complexprogrammer.uz.models.Response;
import exchangerates.complexprogrammer.uz.services.Flags;
import exchangerates.complexprogrammer.uz.services.Formatters;
import exchangerates.complexprogrammer.uz.services.LocaleHelper;

public class RatesAdapter extends ListAdapter<RatesAdapter.Item, RatesAdapter.Holder> {

    public interface Listener {
        void onRateClick(Response rate);

        void onFavoriteClick(Response rate);
    }

    /** A row with everything that affects how it looks, so DiffUtil rebinds exactly the changed rows. */
    static class Item {
        final Response rate;
        final boolean favorite, first, last;

        Item(Response rate, boolean favorite, boolean first, boolean last) {
            this.rate = rate;
            this.favorite = favorite;
            this.first = first;
            this.last = last;
        }
    }

    private static final DiffUtil.ItemCallback<Item> DIFF = new DiffUtil.ItemCallback<Item>() {
        @Override
        public boolean areItemsTheSame(@NonNull Item a, @NonNull Item b) {
            return a.rate.getCcy().equals(b.rate.getCcy());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Item a, @NonNull Item b) {
            return a.favorite == b.favorite && a.first == b.first && a.last == b.last
                    && a.rate.getRateValue() == b.rate.getRateValue()
                    && a.rate.getDiffValue() == b.rate.getDiffValue()
                    && a.rate.getNominalValue() == b.rate.getNominalValue();
        }
    };

    private final Listener listener;

    public RatesAdapter(Listener listener) {
        super(DIFF);
        this.listener = listener;
    }

    public void submit(List<Response> rates, Set<String> favorites, Runnable onCommitted) {
        List<Item> items = new ArrayList<>(rates.size());
        for (int i = 0; i < rates.size(); i++) {
            Response rate = rates.get(i);
            items.add(new Item(rate, favorites.contains(rate.getCcy()), i == 0, i == rates.size() - 1));
        }
        submitList(items, onCommitted);
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.row_rate, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        holder.bind(getItem(position));
    }

    class Holder extends RecyclerView.ViewHolder {
        final ImageView flag;
        final TextView code, name, rate, diff;
        final ImageButton favorite;

        Holder(View view) {
            super(view);
            flag = view.findViewById(R.id.flag);
            code = view.findViewById(R.id.code);
            name = view.findViewById(R.id.name);
            rate = view.findViewById(R.id.rate);
            diff = view.findViewById(R.id.diff);
            favorite = view.findViewById(R.id.favorite);
        }

        void bind(Item row) {
            Context context = itemView.getContext();
            Response item = row.rate;
            String currencyName = item.getName(LocaleHelper.getContentLanguage(context));
            String rateText = Formatters.money(context, item.getRateValue());

            // Rows read as one group: big corners outside, small ones between rows.
            float density = context.getResources().getDisplayMetrics().density;
            float top = (row.first ? 24 : 8) * density;
            float bottom = (row.last ? 24 : 8) * density;
            ((MaterialCardView) itemView).setShapeAppearanceModel(ShapeAppearanceModel.builder()
                    .setTopLeftCornerSize(top).setTopRightCornerSize(top)
                    .setBottomLeftCornerSize(bottom).setBottomRightCornerSize(bottom).build());

            Flags.load(flag, item.getCcy());
            code.setText(Formatters.nominal(item));
            name.setText(currencyName);
            rate.setText(rateText);
            double change = item.getDiffValue();
            RateViews.bindChange(diff, item, ContextCompat.getColor(context, Formatters.trendColor(change)),
                    ContextCompat.getColor(context, Formatters.trendContainerColor(change)));

            favorite.setImageResource(row.favorite ? R.drawable.ic_star : R.drawable.ic_star_border);
            ImageViewCompat.setImageTintList(favorite, ColorStateList.valueOf(ContextCompat.getColor(context,
                    row.favorite ? R.color.favorite : R.color.text_secondary)));
            favorite.setContentDescription(context.getString(
                    row.favorite ? R.string.favorites_remove : R.string.favorites_add, item.getCcy()));
            favorite.setOnClickListener(v -> listener.onFavoriteClick(item));

            itemView.setContentDescription(context.getString(R.string.row_description,
                    Formatters.nominal(item), currencyName, rateText, Formatters.change(context, item)));
            itemView.setOnClickListener(v -> listener.onRateClick(item));
        }
    }
}
