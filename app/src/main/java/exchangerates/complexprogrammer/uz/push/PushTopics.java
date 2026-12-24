package exchangerates.complexprogrammer.uz.push;

import android.content.Context;

import com.google.firebase.messaging.FirebaseMessaging;

import exchangerates.complexprogrammer.uz.services.AppPrefs;
import exchangerates.complexprogrammer.uz.services.LocaleHelper;
import exchangerates.complexprogrammer.uz.services.Messages;

/** The site sends news to topics: "all" and the user's language (driving/push.py there). No token leaves the phone. */
public class PushTopics {
    private static final String ALL = "all";
    private static final String[] LANGUAGES = {"lang_uz", "lang_ru", "lang_en"};

    /** Subscribes to the topics of the current language, or leaves them all if the user turned news off. */
    public static void sync(Context base) {
        Context context = base.getApplicationContext();
        String wanted = AppPrefs.isNewsEnabled(context) ? "lang_" + Messages.language(LocaleHelper.localized(context)) : "";
        if (wanted.equals(AppPrefs.getPushTopic(context))) return;
        FirebaseMessaging messaging = FirebaseMessaging.getInstance();
        for (String topic : LANGUAGES) {
            if (!topic.equals(wanted)) messaging.unsubscribeFromTopic(topic);
        }
        if (wanted.isEmpty()) {
            messaging.unsubscribeFromTopic(ALL).addOnSuccessListener(done -> AppPrefs.setPushTopic(context, wanted));
        } else {
            messaging.subscribeToTopic(ALL);
            messaging.subscribeToTopic(wanted).addOnSuccessListener(done -> AppPrefs.setPushTopic(context, wanted));
        }
    }
}
