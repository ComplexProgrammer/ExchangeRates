package exchangerates.complexprogrammer.uz.ui;

import android.content.Context;
import android.text.method.LinkMovementMethod;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.text.HtmlCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.util.Objects;

import exchangerates.complexprogrammer.uz.R;
import exchangerates.complexprogrammer.uz.models.AppMessage;
import exchangerates.complexprogrammer.uz.services.Formatters;
import exchangerates.complexprogrammer.uz.services.Links;

public class MessagesAdapter extends ListAdapter<AppMessage, MessagesAdapter.Holder> {
    private static final DiffUtil.ItemCallback<AppMessage> DIFF = new DiffUtil.ItemCallback<AppMessage>() {
        @Override
        public boolean areItemsTheSame(@NonNull AppMessage a, @NonNull AppMessage b) {
            return a.id == b.id;
        }

        @Override
        public boolean areContentsTheSame(@NonNull AppMessage a, @NonNull AppMessage b) {
            return Objects.equals(a.title, b.title) && Objects.equals(a.text, b.text)
                    && Objects.equals(a.image, b.image) && Objects.equals(a.url, b.url);
        }
    };

    private final int seen;

    public MessagesAdapter(int seen) {
        super(DIFF);
        this.seen = seen;
    }

    public int getSeen() {
        return seen;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.row_message, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        holder.bind(getItem(position), getItem(position).id > seen);
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ImageView image;
        final TextView title, text, date;
        final View fresh, open;

        Holder(View view) {
            super(view);
            image = view.findViewById(R.id.image);
            title = view.findViewById(R.id.title);
            text = view.findViewById(R.id.text);
            date = view.findViewById(R.id.date);
            fresh = view.findViewById(R.id.fresh);
            open = view.findViewById(R.id.open);
            text.setMovementMethod(LinkMovementMethod.getInstance());
        }

        void bind(AppMessage message, boolean isNew) {
            Context context = itemView.getContext();
            RemoteImage.load(image, message.image);
            setText(title, message.title);
            setText(text, message.text == null ? "" : HtmlCompat.fromHtml(
                    message.text.replace("\n", "<br>"), HtmlCompat.FROM_HTML_MODE_COMPACT));
            date.setText(Formatters.isoDate(context, message.created));
            fresh.setVisibility(isNew ? View.VISIBLE : View.GONE);
            boolean hasLink = message.url != null && message.url.startsWith("https://");
            open.setVisibility(hasLink ? View.VISIBLE : View.GONE);
            open.setOnClickListener(hasLink ? v -> Links.open(context, message.url) : null);
        }

        private static void setText(TextView view, CharSequence value) {
            view.setText(value);
            view.setVisibility(value == null || value.length() == 0 ? View.GONE : View.VISIBLE);
        }
    }
}
