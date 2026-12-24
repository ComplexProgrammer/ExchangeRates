package exchangerates.complexprogrammer.uz.services;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.util.ArrayList;
import java.util.List;

import exchangerates.complexprogrammer.uz.models.AppMessage;
import exchangerates.complexprogrammer.uz.models.MessagesData;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** News from complexprogrammer.uz: the last feed is kept for offline reading. A message with an id above "seen" is new. */
public class Messages {
    public interface Listener {
        void onFinished(boolean success);
    }

    private static final String FILE = "messages";
    private static final String KEY_FEED = "feed";
    private static final String KEY_FEED_LANGUAGE = "feed_language";
    private static final String KEY_SEEN = "seen";
    private static final Gson gson = new Gson();
    private static final MutableLiveData<Integer> unread = new MutableLiveData<>();

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** The site has one Uzbek feed for both alphabets. */
    public static String language(Context context) {
        String language = LocaleHelper.getLocale(context).getLanguage();
        return "uz".equals(language) || "ru".equals(language) ? language : "en";
    }

    /** Number of new messages, updated after every refresh. */
    public static LiveData<Integer> unread() {
        return unread;
    }

    /** Newest first; empty when nothing was loaded in the current language yet. */
    public static List<AppMessage> cached(Context context) {
        SharedPreferences prefs = prefs(context);
        if (!language(context).equals(prefs.getString(KEY_FEED_LANGUAGE, null))) return new ArrayList<>();
        try {
            MessagesData data = gson.fromJson(prefs.getString(KEY_FEED, "{}"), MessagesData.class);
            return data == null || data.messages == null ? new ArrayList<>() : data.messages;
        } catch (JsonParseException e) {
            return new ArrayList<>();
        }
    }

    public static void refresh(Context base, @Nullable Listener listener) {
        Context context = base.getApplicationContext();
        String language = language(LocaleHelper.localized(context));
        ApiClient.getInterface(context).getMessages(language).enqueue(new Callback<MessagesData>() {
            @Override
            public void onResponse(@NonNull Call<MessagesData> call, @NonNull Response<MessagesData> response) {
                MessagesData data = response.body();
                boolean ok = response.isSuccessful() && data != null && data.messages != null;
                if (ok) {
                    prefs(context).edit().putString(KEY_FEED, gson.toJson(data))
                            .putString(KEY_FEED_LANGUAGE, language).apply();
                    // Messages older than the installation are not news.
                    if (!prefs(context).contains(KEY_SEEN)) setSeen(context, newestId(data.messages));
                    unread.setValue(countNew(data.messages, seen(context)));
                }
                if (listener != null) listener.onFinished(ok);
            }

            @Override
            public void onFailure(@NonNull Call<MessagesData> call, @NonNull Throwable t) {
                if (listener != null) listener.onFinished(false);
            }
        });
    }

    public static int seen(Context context) {
        return prefs(context).getInt(KEY_SEEN, 0);
    }

    /** Only moves forward: a message seen on one phone is seen on all phones of the account. */
    public static void setSeen(Context context, int id) {
        if (id < seen(context) || id == seen(context) && prefs(context).contains(KEY_SEEN)) return;
        prefs(context).edit().putInt(KEY_SEEN, id).apply();
    }

    /** Called when a push arrives, so that the first message is new even if the feed was never loaded. */
    public static void onArrived(Context context, int id) {
        if (id > 0 && !prefs(context).contains(KEY_SEEN)) setSeen(context, id - 1);
    }

    public static void markAllSeen(Context context) {
        setSeen(context, newestId(cached(context)));
        updateUnread(context);
    }

    /** Call on the main thread. */
    public static void updateUnread(Context context) {
        unread.setValue(countNew(cached(context), seen(context)));
    }

    static int newestId(List<AppMessage> messages) {
        int newest = 0;
        for (AppMessage message : messages) newest = Math.max(newest, message.id);
        return newest;
    }

    static int countNew(List<AppMessage> messages, int seen) {
        int count = 0;
        for (AppMessage message : messages) if (message.id > seen) count++;
        return count;
    }
}
