package exchangerates.complexprogrammer.uz;

import android.Manifest;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.splashscreen.SplashScreen;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import exchangerates.complexprogrammer.uz.ads.AdManager;
import exchangerates.complexprogrammer.uz.models.Response;
import exchangerates.complexprogrammer.uz.push.PushTopics;
import exchangerates.complexprogrammer.uz.services.Account;
import exchangerates.complexprogrammer.uz.services.AppPrefs;
import exchangerates.complexprogrammer.uz.services.LocaleHelper;
import exchangerates.complexprogrammer.uz.services.Messages;
import exchangerates.complexprogrammer.uz.services.NetworkUtil;
import exchangerates.complexprogrammer.uz.services.RatesRepository;
import exchangerates.complexprogrammer.uz.ui.AppUpdate;
import exchangerates.complexprogrammer.uz.ui.LineChartView;
import exchangerates.complexprogrammer.uz.ui.RateViews;
import exchangerates.complexprogrammer.uz.ui.RatesAdapter;
import exchangerates.complexprogrammer.uz.ui.ReviewPrompt;
import exchangerates.complexprogrammer.uz.ui.Screen;
import exchangerates.complexprogrammer.uz.ui.TextChanged;
import exchangerates.complexprogrammer.uz.widget.RatesWidgetProvider;
import exchangerates.complexprogrammer.uz.work.Notifier;
import exchangerates.complexprogrammer.uz.work.RatesWorker;

/** Summary of the main currency, then the searchable list of all rates. */
public class MainActivity extends AppCompatActivity implements RatesAdapter.Listener {
    private static final long MAX_SPLASH_MS = 2000;
    private static final long STALE_MS = TimeUnit.MINUTES.toMillis(30);
    private static final String STATE_FILTER = "filter";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private RatesAdapter adapter;
    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView list;
    private AppBarLayout appBar;
    private TextView header, offlineBanner, empty;
    private EditText search;
    private View errorState, hero, searchBlock;
    private LineChartView heroChart;
    private CircularProgressIndicator progress;
    private FrameLayout adContainer;

    private List<Response> rates = new ArrayList<>();
    private int filter = R.id.filter_all;
    private String heroCcy;
    private boolean keepSplash = true;
    private boolean loading;
    private boolean openedCurrency;
    private long lastFetch;

    private final ActivityResultLauncher<String> notificationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                // Without it news still wait behind the bell.
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen splash = SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        String migrated = AppPrefs.migrateLegacyLanguage(this);
        if (migrated != null) {
            // Recreates the activity in the language picked in the old version.
            LocaleHelper.setLanguage(this, migrated);
        }

        setContentView(R.layout.activity_main);
        appBar = findViewById(R.id.app_bar);
        header = findViewById(R.id.header);
        offlineBanner = findViewById(R.id.offline_banner);
        hero = findViewById(R.id.hero);
        heroChart = findViewById(R.id.hero_chart);
        searchBlock = findViewById(R.id.search_block);
        search = findViewById(R.id.search);
        empty = findViewById(R.id.empty);
        errorState = findViewById(R.id.error_state);
        progress = findViewById(R.id.progress);
        adContainer = findViewById(R.id.ad_container);
        swipeRefresh = findViewById(R.id.swipe_refresh);
        list = findViewById(R.id.list);

        Screen.applySideMargin(findViewById(R.id.header_block), searchBlock, list);
        Screen.applyInsets(findViewById(R.id.root), list, adContainer);

        adapter = new RatesAdapter(this);
        list.setAdapter(adapter);
        if (list.getItemAnimator() instanceof SimpleItemAnimator) {
            ((SimpleItemAnimator) list.getItemAnimator()).setSupportsChangeAnimations(false);
        }
        swipeRefresh.setOnChildScrollUpCallback((parent, child) -> list.canScrollVertically(-1));
        swipeRefresh.setOnRefreshListener(this::refresh);
        swipeRefresh.setColorSchemeColors(ContextCompat.getColor(this, R.color.brand));
        swipeRefresh.setProgressBackgroundColorSchemeResource(R.color.surface);
        findViewById(R.id.retry).setOnClickListener(v -> refresh());
        findViewById(R.id.settings).setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        hero.setOnClickListener(v -> {
            if (heroCcy != null) openCurrency(heroCcy);
        });
        bindMessages();
        // Another phone of the same account changed the favorites.
        Account.get(this).changes().observe(this, change -> render(false));
        if (savedInstanceState != null) filter = savedInstanceState.getInt(STATE_FILTER, filter);
        bindSearch();

        // Show saved rates instantly; the network refresh happens behind them.
        List<Response> cached = AppPrefs.getCachedRates(this);
        if (cached != null) {
            showRates(cached);
            // The language or the dark theme may have changed since the widget was drawn.
            RatesWidgetProvider.updateAll(getApplicationContext(), cached);
            keepSplash = false;
        }
        splash.setKeepOnScreenCondition(() -> keepSplash);
        handler.postDelayed(() -> keepSplash = false, MAX_SPLASH_MS);

        AdManager.init(this, () -> {
            AdManager.loadBanner(this, adContainer);
            // After the consent form, so that two questions never overlap.
            askForNotifications();
        });
        new AppUpdate(this, findViewById(R.id.coordinator));
    }

    private void bindMessages() {
        View button = findViewById(R.id.messages);
        TextView badge = findViewById(R.id.messages_badge);
        button.setOnClickListener(v -> startActivity(new Intent(this, MessagesActivity.class)));
        Messages.unread().observe(this, count -> {
            badge.setText(count > 9 ? "9+" : String.valueOf(count));
            badge.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
            button.setContentDescription(count > 0
                    ? getString(R.string.messages_new, count) : getString(R.string.messages));
        });
        Messages.updateUnread(this);
    }

    private void askForNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && !Notifier.canNotify(this) && AppPrefs.isNewsEnabled(this)
                && AppPrefs.shouldAskNotifications(this)) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void bindSearch() {
        search.addTextChangedListener(new TextChanged(() -> render(true)));
        search.setOnFocusChangeListener((v, focused) -> {
            // Gives the results the whole space above the keyboard.
            if (focused) appBar.setExpanded(false);
        });
        search.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            hideKeyboard();
            return true;
        });

        ChipGroup filters = findViewById(R.id.filters);
        filters.check(filter);
        filters.setOnCheckedStateChangeListener((group, ids) -> {
            filter = group.getCheckedChipId();
            render(true);
        });

        // Back leaves the search first, then the app.
        OnBackPressedCallback leaveSearch = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                search.setText("");
                search.clearFocus();
                appBar.setExpanded(true);
            }
        };
        search.addTextChangedListener(new TextChanged(() -> leaveSearch.setEnabled(search.length() > 0)));
        getOnBackPressedDispatcher().addCallback(this, leaveSearch);
    }

    private void hideKeyboard() {
        search.clearFocus();
        InputMethodManager keyboard = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (keyboard != null) keyboard.hideSoftInputFromWindow(search.getWindowToken(), 0);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_FILTER, filter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!rates.isEmpty()) render(false);
        // Also catches an app left open overnight.
        if (lastFetch == 0 || SystemClock.elapsedRealtime() - lastFetch > STALE_MS) refresh();
        // Hides the banner once the user earned the ad-free period.
        if (AdManager.isReady()) AdManager.loadBanner(this, adContainer);
        // The language may have changed, so the topic and the feed are checked again.
        PushTopics.sync(this);
        Messages.refresh(this, null);
        Account.get(this).syncIfNeeded();
        if (openedCurrency) {
            openedCurrency = false;
            ReviewPrompt.askIfGoodMoment(this);
        }
    }

    private void refresh() {
        if (loading) return;
        loading = true;
        if (rates.isEmpty()) {
            progress.setVisibility(View.VISIBLE);
            errorState.setVisibility(View.GONE);
        }
        RatesRepository.fetch(this, new RatesRepository.RatesCallback() {
            @Override
            public void onRates(@NonNull List<Response> fresh) {
                RatesWorker.onRatesUpdated(getApplicationContext(), fresh);
                if (!finishLoading()) return;
                lastFetch = SystemClock.elapsedRealtime();
                offlineBanner.setVisibility(View.GONE);
                showRates(fresh);
            }

            @Override
            public void onError() {
                if (!finishLoading()) return;
                if (rates.isEmpty()) {
                    errorState.setVisibility(View.VISIBLE);
                    ((TextView) findViewById(R.id.error_text)).setText(NetworkUtil.isOnline(MainActivity.this)
                            ? R.string.error_loading : R.string.no_internet_is_available);
                } else {
                    offlineBanner.setText(getString(R.string.offline_banner, rates.get(0).getDate()));
                    offlineBanner.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    /** Returns false when the screen is already gone. */
    private boolean finishLoading() {
        loading = false;
        keepSplash = false;
        if (isFinishing() || isDestroyed()) return false;
        swipeRefresh.setRefreshing(false);
        progress.setVisibility(View.GONE);
        return true;
    }

    private void showRates(List<Response> data) {
        rates = data;
        errorState.setVisibility(View.GONE);
        hero.setVisibility(View.VISIBLE);
        searchBlock.setVisibility(View.VISIBLE);
        header.setText(getString(R.string.rates_source) + " · " + data.get(0).getDate());
        render(false);
    }

    private void render(boolean toTop) {
        if (rates.isEmpty()) return;
        Set<String> favorites = AppPrefs.getFavorites(this);
        List<Response> sorted = RatesRepository.sortFavoritesFirst(rates, favorites);
        bindHero(sorted.get(0));

        String query = search.getText().toString();
        List<Response> shown = new ArrayList<>();
        for (Response rate : sorted) {
            if (passesFilter(rate, favorites) && rate.matches(query)) shown.add(rate);
        }
        adapter.submit(shown, favorites, toTop ? () -> list.scrollToPosition(0) : null);
        boolean noFavorites = filter == R.id.filter_favorites && favorites.isEmpty();
        empty.setText(noFavorites ? R.string.favorites_empty : R.string.nothing_found);
        empty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private boolean passesFilter(Response rate, Set<String> favorites) {
        if (filter == R.id.filter_favorites) return favorites.contains(rate.getCcy());
        if (filter == R.id.filter_rising) return rate.getDiffValue() > 0;
        if (filter == R.id.filter_falling) return rate.getDiffValue() < 0;
        return true;
    }

    /** The first favorite, USD unless the user chose otherwise, with its last 30 days. */
    private void bindHero(Response rate) {
        RateViews.bindHero(hero, rate);
        String ccy = rate.getCcy();
        if (ccy.equals(heroCcy)) return;
        heroCcy = ccy;
        heroChart.setPoints(null);
        RatesRepository.history(this, ccy, RatesRepository.Period.MONTH, points -> {
            if (!isDestroyed() && ccy.equals(heroCcy)) heroChart.setPoints(points);
        });
    }

    @Override
    public void onRateClick(Response rate) {
        openCurrency(rate.getCcy());
    }

    private void openCurrency(String ccy) {
        openedCurrency = true;
        startActivity(DetailActivity.intent(this, ccy));
    }

    @Override
    public void onFavoriteClick(Response rate) {
        AppPrefs.toggleFavorite(this, rate.getCcy());
        render(false);
        RatesWidgetProvider.updateAll(getApplicationContext(), rates);
    }

    @Override
    protected void onStop() {
        super.onStop();
        Account.get(this).syncIfNeeded();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        AdManager.destroyBanner(adContainer);
        super.onDestroy();
    }
}
