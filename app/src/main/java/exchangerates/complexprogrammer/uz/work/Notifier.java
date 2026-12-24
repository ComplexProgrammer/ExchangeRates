package exchangerates.complexprogrammer.uz.work;

import android.annotation.SuppressLint;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Build;
import android.service.notification.StatusBarNotification;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.TaskStackBuilder;
import androidx.core.content.ContextCompat;

import java.util.List;
import java.util.Set;

import exchangerates.complexprogrammer.uz.DetailActivity;
import exchangerates.complexprogrammer.uz.MainActivity;
import exchangerates.complexprogrammer.uz.MessagesActivity;
import exchangerates.complexprogrammer.uz.R;
import exchangerates.complexprogrammer.uz.models.RateAlert;
import exchangerates.complexprogrammer.uz.models.Response;
import exchangerates.complexprogrammer.uz.services.AppPrefs;
import exchangerates.complexprogrammer.uz.services.Formatters;
import exchangerates.complexprogrammer.uz.services.LocaleHelper;
import exchangerates.complexprogrammer.uz.services.RatesRepository;

public class Notifier {
    private static final String CHANNEL_DAILY = "daily";
    private static final String CHANNEL_ALERTS = "alerts";
    private static final String CHANNEL_NEWS = "news";
    private static final String TAG_NEWS = "news";
    private static final int DAILY_ID = 1;

    public static void createChannels(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL_DAILY,
                context.getString(R.string.channel_daily), NotificationManager.IMPORTANCE_DEFAULT));
        manager.createNotificationChannel(new NotificationChannel(CHANNEL_ALERTS,
                context.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_HIGH));
        manager.createNotificationChannel(new NotificationChannel(CHANNEL_NEWS,
                context.getString(R.string.pref_news), NotificationManager.IMPORTANCE_DEFAULT));
    }

    /** Lists favorite currencies (USD, EUR, RUB by default) for the new date. */
    static void showDaily(Context base, List<Response> rates) {
        Context context = LocaleHelper.localized(base);
        Set<String> favorites = AppPrefs.getFavorites(context);
        NotificationCompat.InboxStyle style = new NotificationCompat.InboxStyle();
        StringBuilder summary = new StringBuilder();
        int lines = 0;
        for (Response rate : RatesRepository.sortFavoritesFirst(rates, favorites)) {
            if (lines >= 5 || (lines >= 3 && !favorites.contains(rate.getCcy()))) break;
            String line = Formatters.nominal(rate) + " = " + Formatters.moneyWithUnit(context, rate.getRateValue())
                    + "  " + Formatters.signed(context, rate.getDiffValue());
            style.addLine(line);
            if (lines < 2) summary.append(lines == 0 ? "" : " · ").append(line);
            lines++;
        }
        String title = context.getString(R.string.daily_title, rates.get(0).getDate());
        Intent intent = new Intent(context, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        notify(context, DAILY_ID, new NotificationCompat.Builder(context, CHANNEL_DAILY)
                .setSmallIcon(R.drawable.ic_stat_rates)
                .setContentTitle(title)
                .setContentText(summary)
                .setStyle(style.setBigContentTitle(title))
                .setContentIntent(PendingIntent.getActivity(context, 0, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true));
    }

    /** Returns false when notifications are off, so the caller can keep the alert for later. */
    static boolean showAlert(Context base, RateAlert alert, Response rate) {
        Context context = LocaleHelper.localized(base);
        String text = context.getString(alert.above ? R.string.alert_triggered_above : R.string.alert_triggered_below,
                Formatters.nominal(rate), Formatters.money(context, alert.value),
                Formatters.moneyWithUnit(context, rate.getRateValue()));
        Intent intent = DetailActivity.intent(context, rate.getCcy());
        int id = 100 + Math.abs((alert.ccy + alert.value).hashCode() % 10000);
        // Back from the currency leads to the list, not out of the app.
        PendingIntent open = TaskStackBuilder.create(context).addNextIntentWithParentStack(intent)
                .getPendingIntent(id, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return notify(context, id, new NotificationCompat.Builder(context, CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_stat_rates)
                .setContentTitle(context.getString(R.string.alert_set))
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(open)
                .setAutoCancel(true));
    }

    /** A message from the site. Tapping it opens the list of messages. */
    public static void showNews(Context base, int id, String title, String body, @Nullable Bitmap picture) {
        Context context = LocaleHelper.localized(base);
        PendingIntent open = TaskStackBuilder.create(context)
                .addNextIntentWithParentStack(new Intent(context, MessagesActivity.class))
                .getPendingIntent(0, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_NEWS)
                .setSmallIcon(R.drawable.ic_stat_rates)
                .setContentTitle(title.isEmpty() ? context.getString(R.string.app_name) : title)
                .setContentText(body)
                .setContentIntent(open)
                .setAutoCancel(true);
        if (picture == null) {
            builder.setStyle(new NotificationCompat.BigTextStyle().bigText(body));
        } else {
            builder.setLargeIcon(picture)
                    .setStyle(new NotificationCompat.BigPictureStyle().bigPicture(picture).setSummaryText(body));
        }
        notify(context, TAG_NEWS, id, builder);
    }

    /** The messages were read in the app. */
    public static void clearNews(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        for (StatusBarNotification shown : manager.getActiveNotifications()) {
            if (TAG_NEWS.equals(shown.getTag())) manager.cancel(TAG_NEWS, shown.getId());
        }
    }

    private static boolean notify(Context context, int id, NotificationCompat.Builder builder) {
        return notify(context, null, id, builder);
    }

    @SuppressLint("MissingPermission")
    private static boolean notify(Context context, @Nullable String tag, int id, NotificationCompat.Builder builder) {
        if (!canNotify(context)) return false;
        builder.setColor(ContextCompat.getColor(context, R.color.brand));
        NotificationManagerCompat.from(context).notify(tag, id, builder.build());
        return true;
    }

    public static boolean canNotify(Context context) {
        return NotificationManagerCompat.from(context).areNotificationsEnabled();
    }
}
