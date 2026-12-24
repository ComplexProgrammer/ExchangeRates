package exchangerates.complexprogrammer.uz.push;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.Map;

import exchangerates.complexprogrammer.uz.services.AppPrefs;
import exchangerates.complexprogrammer.uz.services.Messages;
import exchangerates.complexprogrammer.uz.ui.RemoteImage;
import exchangerates.complexprogrammer.uz.work.Notifier;

/** Receives news. They carry only data, so the app itself draws the notification, also in the background. */
public class PushService extends FirebaseMessagingService {
    // Its replacement, onRegistered(), only runs in the installation id mode; news go through topics.
    @SuppressWarnings("deprecation")
    @Override
    public void onNewToken(@NonNull String token) {
        // Topics belong to the token, so a new one has to subscribe again.
        AppPrefs.setPushTopic(this, null);
        PushTopics.sync(this);
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage message) {
        Map<String, String> data = message.getData();
        if (!AppPrefs.isNewsEnabled(this) || !"app_message".equals(data.get("type"))) return;
        String title = text(data, "title"), body = text(data, "body");
        if (title.isEmpty() && body.isEmpty()) return;
        int id;
        try {
            id = Integer.parseInt(text(data, "id"));
        } catch (NumberFormatException e) {
            id = 0;
        }
        Messages.onArrived(this, id);
        Notifier.showNews(this, id, title, body, RemoteImage.download(this, text(data, "image")));
        new Handler(Looper.getMainLooper()).post(() -> Messages.refresh(this, null));
    }

    private static String text(Map<String, String> data, String key) {
        String value = data.get(key);
        return value == null ? "" : value;
    }
}
