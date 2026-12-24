package exchangerates.complexprogrammer.uz;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;

import exchangerates.complexprogrammer.uz.ads.AdManager;
import exchangerates.complexprogrammer.uz.models.HistoryPoint;
import exchangerates.complexprogrammer.uz.models.RateAlert;
import exchangerates.complexprogrammer.uz.models.Response;
import exchangerates.complexprogrammer.uz.services.Account;
import exchangerates.complexprogrammer.uz.services.AppPrefs;
import exchangerates.complexprogrammer.uz.services.Flags;
import exchangerates.complexprogrammer.uz.services.Formatters;
import exchangerates.complexprogrammer.uz.services.RatesRepository;
import exchangerates.complexprogrammer.uz.ui.AmountInput;
import exchangerates.complexprogrammer.uz.ui.LineChartView;
import exchangerates.complexprogrammer.uz.ui.RateViews;
import exchangerates.complexprogrammer.uz.ui.Screen;
import exchangerates.complexprogrammer.uz.widget.RatesWidgetProvider;
import exchangerates.complexprogrammer.uz.work.Notifier;

/** One currency: rate summary, two-way converter, history chart, favorite, alert and share. */
public class DetailActivity extends AppCompatActivity {
    private static final String EXTRA_CCY = "ccy";
    private static final String STATE_REVERSED = "reversed";
    private static final String STATE_AMOUNT = "amount";
    private static final String STATE_PERIOD = "period";

    private Response rate;
    private AmountInput topInput, bottomInput;
    private LineChartView chart;
    private View chartProgress, chartError, stats;
    private TextView periodChange;
    private FrameLayout adContainer;
    private boolean reversed; // false: currency → so'm, true: so'm → currency
    private int periodId = R.id.period_month;
    private int historyRequest;

    private final ActivityResultLauncher<String> notificationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted) Toast.makeText(this, R.string.notification_permission_denied, Toast.LENGTH_LONG).show();
            });

    /** Only the code travels in the intent, so a notification opened later still shows current rates. */
    public static Intent intent(Context context, String ccy) {
        return new Intent(context, DetailActivity.class).putExtra(EXTRA_CCY, ccy);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        rate = RatesRepository.find(AppPrefs.getCachedRates(this), getIntent().getStringExtra(EXTRA_CCY));
        if (rate == null) {
            // Nothing to show, for example after the app data was cleared.
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
            finish();
            return;
        }
        setContentView(R.layout.activity_detail);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(rate.getCcy());
        }

        adContainer = findViewById(R.id.ad_container);
        Screen.applySideMargin(findViewById(R.id.content));
        Screen.applyInsets(findViewById(R.id.root), findViewById(R.id.scroll), adContainer);

        double amount = 1;
        if (savedInstanceState != null) {
            reversed = savedInstanceState.getBoolean(STATE_REVERSED);
            amount = savedInstanceState.getDouble(STATE_AMOUNT);
            periodId = savedInstanceState.getInt(STATE_PERIOD, periodId);
        }
        if (savedInstanceState == null) AppPrefs.countCurrencyOpened(this);
        bindSummary();
        bindConverter(amount);
        bindChart();

        AdManager.init(this, () -> AdManager.loadBanner(this, adContainer));
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (topInput == null) return;
        outState.putBoolean(STATE_REVERSED, reversed);
        outState.putDouble(STATE_AMOUNT, topInput.getValue());
        outState.putInt(STATE_PERIOD, periodId);
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Favorites and alerts may have changed here.
        Account.get(this).syncIfNeeded();
    }

    @Override
    protected void onDestroy() {
        AdManager.destroyBanner(adContainer);
        super.onDestroy();
    }

    private void bindSummary() {
        View hero = findViewById(R.id.hero);
        RateViews.bindHero(hero, rate);
        hero.findViewById(R.id.hero_arrow).setVisibility(View.GONE);
        hero.findViewById(R.id.hero_chart).setVisibility(View.GONE);
        TextView caption = hero.findViewById(R.id.hero_caption);
        caption.setText(getString(R.string.rates_for_date, rate.getDate()) + " · " + getString(R.string.rates_source));
        caption.setVisibility(View.VISIBLE);
    }

    // Converter

    private void bindConverter(double amount) {
        topInput = new AmountInput(findViewById(R.id.top_input), () -> convert(topInput, bottomInput, true));
        bottomInput = new AmountInput(findViewById(R.id.bottom_input), () -> convert(bottomInput, topInput, false));
        applyConverterCurrencies();
        topInput.setValue(amount);
        convert(topInput, bottomInput, true);

        findViewById(R.id.swap).setOnClickListener(v -> {
            // The result moves to the top, so the user continues from it.
            double result = bottomInput.getValue();
            reversed = !reversed;
            applyConverterCurrencies();
            topInput.setValue(result);
            convert(topInput, bottomInput, true);
        });
    }

    private void applyConverterCurrencies() {
        bindCurrency(R.id.top_flag, R.id.top_code, !reversed);
        bindCurrency(R.id.bottom_flag, R.id.bottom_code, reversed);
    }

    private void bindCurrency(int flagId, int codeId, boolean foreign) {
        Flags.load(findViewById(flagId), foreign ? rate.getCcy() : "UZS");
        ((TextView) findViewById(codeId)).setText(foreign ? rate.getCcy() : getString(R.string.sum));
    }

    /** {@code fromTop}: the top field was edited. */
    private void convert(AmountInput source, AmountInput target, boolean fromTop) {
        double amount = source.getValue();
        boolean currencyToSum = fromTop != reversed;
        // NaN from an empty field stays NaN and clears the other one.
        target.setValue(currencyToSum ? amount * rate.getUnitRate() : amount / rate.getUnitRate());
    }

    // History chart

    private void bindChart() {
        chart = findViewById(R.id.chart);
        chartProgress = findViewById(R.id.chart_progress);
        chartError = findViewById(R.id.chart_error);
        stats = findViewById(R.id.stats);
        periodChange = findViewById(R.id.period_change);
        findViewById(R.id.chart_retry).setOnClickListener(v -> loadHistory());
        MaterialButtonToggleGroup periods = findViewById(R.id.periods);
        periods.check(periodId);
        periods.addOnButtonCheckedListener((group, id, checked) -> {
            if (!checked || id == periodId) return;
            periodId = id;
            loadHistory();
        });
        loadHistory();
    }

    private RatesRepository.Period period() {
        if (periodId == R.id.period_week) return RatesRepository.Period.WEEK;
        if (periodId == R.id.period_year) return RatesRepository.Period.YEAR;
        return RatesRepository.Period.MONTH;
    }

    private void loadHistory() {
        int request = ++historyRequest;
        chart.setPoints(null);
        chartError.setVisibility(View.GONE);
        periodChange.setText("");
        stats.setVisibility(View.INVISIBLE);
        chartProgress.setVisibility(View.VISIBLE);
        RatesRepository.history(this, rate.getCcy(), period(), points -> {
            if (request != historyRequest || isDestroyed()) return;
            chartProgress.setVisibility(View.GONE);
            if (points == null) {
                chartError.setVisibility(View.VISIBLE);
                return;
            }
            chart.setPoints(points);
            showStats(points);
        });
    }

    private void showStats(List<HistoryPoint> points) {
        double first = points.get(0).rate;
        double last = points.get(points.size() - 1).rate;
        double percent = first == 0 ? 0 : (last - first) / first * 100;
        periodChange.setText(getString(R.string.period_change,
                Formatters.signed(this, last - first) + " (" + Formatters.signedPercent(this, percent) + ")"));
        periodChange.setTextColor(ContextCompat.getColor(this, Formatters.trendColor(last - first)));

        double min = first, max = first;
        for (HistoryPoint point : points) {
            min = Math.min(min, point.rate);
            max = Math.max(max, point.rate);
        }
        ((TextView) findViewById(R.id.stat_min)).setText(Formatters.money(this, min));
        ((TextView) findViewById(R.id.stat_max)).setText(Formatters.money(this, max));
        stats.setVisibility(View.VISIBLE);
    }

    // Menu: favorite, alert, share

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_detail, menu);
        if (rate != null) updateFavoriteIcon(menu.findItem(R.id.action_favorite));
        return true;
    }

    private void updateFavoriteIcon(MenuItem item) {
        boolean favorite = AppPrefs.getFavorites(this).contains(rate.getCcy());
        item.setTitle(getString(favorite ? R.string.favorites_remove : R.string.favorites_add, rate.getCcy()));
        Drawable icon = ContextCompat.getDrawable(this, favorite ? R.drawable.ic_star : R.drawable.ic_star_border);
        if (favorite && icon != null) {
            icon = icon.mutate();
            icon.setTint(ContextCompat.getColor(this, R.color.favorite));
        }
        item.setIcon(icon);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home) {
            getOnBackPressedDispatcher().onBackPressed();
            return true;
        } else if (id == R.id.action_favorite) {
            AppPrefs.toggleFavorite(this, rate.getCcy());
            updateFavoriteIcon(item);
            List<Response> cached = AppPrefs.getCachedRates(this);
            if (cached != null) RatesWidgetProvider.updateAll(getApplicationContext(), cached);
            return true;
        } else if (id == R.id.action_alert) {
            showAlertSheet();
            return true;
        } else if (id == R.id.action_share) {
            share();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showAlertSheet() {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        sheet.setContentView(R.layout.sheet_alert);
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        sheet.getBehavior().setSkipCollapsed(true);

        TextView title = sheet.findViewById(R.id.title);
        MaterialButtonToggleGroup direction = sheet.findViewById(R.id.direction);
        TextInputLayout valueLayout = sheet.findViewById(R.id.value_layout);
        TextInputEditText valueField = sheet.findViewById(R.id.value);
        View save = sheet.findViewById(R.id.save);
        if (title == null || direction == null || valueLayout == null || valueField == null || save == null) return;

        title.setText(getString(R.string.alert_dialog_title, Formatters.nominal(rate)));
        AmountInput value = new AmountInput(valueField, () -> valueLayout.setError(null));
        value.setValue(rate.getRateValue());
        direction.addOnButtonCheckedListener((group, id, checked) -> valueLayout.setError(null));
        save.setOnClickListener(v -> {
            double threshold = value.getValue();
            if (Double.isNaN(threshold) || threshold <= 0) {
                valueLayout.setError(getString(R.string.alert_invalid));
                return;
            }
            RateAlert alert = new RateAlert(rate.getCcy(), direction.getCheckedButtonId() == R.id.above, threshold);
            if (alert.isTriggeredBy(rate.getRateValue())) {
                valueLayout.setError(getString(alert.above ? R.string.alert_already_above : R.string.alert_already_below));
                return;
            }
            AppPrefs.addAlert(this, alert);
            Toast.makeText(this, R.string.alert_saved, Toast.LENGTH_SHORT).show();
            requestNotificationPermissionIfNeeded();
            sheet.dismiss();
        });
        sheet.show();
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 && !Notifier.canNotify(this)) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void share() {
        String text = getString(R.string.share_text,
                Formatters.nominal(rate),
                Formatters.moneyWithUnit(this, rate.getRateValue()),
                Formatters.change(this, rate),
                rate.getDate());
        Intent intent = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(intent, getString(R.string.share)));
    }
}
