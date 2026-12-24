package exchangerates.complexprogrammer.uz;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.appbar.MaterialToolbar;

import java.util.List;

import exchangerates.complexprogrammer.uz.models.AppMessage;
import exchangerates.complexprogrammer.uz.services.Account;
import exchangerates.complexprogrammer.uz.services.Messages;
import exchangerates.complexprogrammer.uz.services.NetworkUtil;
import exchangerates.complexprogrammer.uz.ui.MessagesAdapter;
import exchangerates.complexprogrammer.uz.ui.Screen;
import exchangerates.complexprogrammer.uz.work.Notifier;

/** News sent from complexprogrammer.uz. Opening the screen marks them all as seen. */
public class MessagesActivity extends AppCompatActivity {
    private static final String STATE_SEEN = "seen";

    private MessagesAdapter adapter;
    private SwipeRefreshLayout swipeRefresh;
    private TextView empty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_messages);
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        empty = findViewById(R.id.empty);
        swipeRefresh = findViewById(R.id.swipe_refresh);
        swipeRefresh.setOnRefreshListener(this::refresh);
        swipeRefresh.setColorSchemeColors(ContextCompat.getColor(this, R.color.brand));
        swipeRefresh.setProgressBackgroundColorSchemeResource(R.color.surface);
        RecyclerView list = findViewById(R.id.list);
        Screen.applySideMargin(list);
        Screen.applyInsets(findViewById(R.id.root), list, null);

        // Messages above this id keep their "new" mark while the screen is open.
        int seen = savedInstanceState == null ? Messages.seen(this) : savedInstanceState.getInt(STATE_SEEN);
        adapter = new MessagesAdapter(seen);
        list.setAdapter(adapter);
        show();
        swipeRefresh.setRefreshing(true);
        refresh();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_SEEN, adapter.getSeen());
    }

    private void refresh() {
        Messages.refresh(this, success -> {
            if (isFinishing() || isDestroyed()) return;
            swipeRefresh.setRefreshing(false);
            show();
            if (success || adapter.getItemCount() > 0) return;
            empty.setText(NetworkUtil.isOnline(this) ? R.string.messages_error : R.string.no_internet_is_available);
        });
    }

    private void show() {
        List<AppMessage> messages = Messages.cached(this);
        adapter.submitList(messages);
        empty.setText(R.string.messages_empty);
        empty.setVisibility(messages.isEmpty() ? View.VISIBLE : View.GONE);
        if (messages.isEmpty()) return;
        Messages.markAllSeen(this);
        Notifier.clearNews(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        Account.get(this).syncIfNeeded();
    }
}
