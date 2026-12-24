package exchangerates.complexprogrammer.uz.services;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import exchangerates.complexprogrammer.uz.models.RateAlert;
import exchangerates.complexprogrammer.uz.models.Response;
import exchangerates.complexprogrammer.uz.widget.RatesWidgetProvider;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;

/**
 * The user's complexprogrammer.uz account, entered with Telegram or Google in the browser. It keeps favorites
 * and rate alerts on all phones of the user. Without an account everything works as before, on this phone only.
 *
 * <p>All methods and callbacks run on the main thread.
 */
public class Account {
    public enum Result {OK, OFFLINE, FAILED}

    public interface ResultListener {
        void onResult(Result result);
    }

    private interface AnswerListener {
        /** {@code status} is 0 when the site could not be reached. */
        void onAnswer(int status, JSONObject json);
    }

    public static final String TELEGRAM = "telegram";
    public static final String GOOGLE = "google";

    private static final String PATH_SYNC = "api/mobile/exchangerates/sync/";
    private static final MediaType JSON = MediaType.get("application/json");
    private static final long REFRESH_MS = 5 * 60_000L;

    /** Both files stay out of the phone's backup (xml/backup_rules.xml). */
    private static final String FILE_SESSION = "account_session";
    private static final String KEY_TOKEN = "token";
    private static final String KEY_VERIFIER = "verifier";

    private static final String FILE_STATE = "account";
    private static final String KEY_OWNER = "owner";
    private static final String KEY_NAME = "name";
    private static final String KEY_INITIALS = "initials";
    private static final String KEY_PHOTO = "photo";
    private static final String KEY_PROVIDERS = "providers";
    /** What the account held after the last sync; the next one sends only the difference. */
    private static final String KEY_FAVORITES = "synced_favorites";
    private static final String KEY_ALERTS = "synced_alerts";
    private static final String KEY_SEEN = "synced_seen";

    @SuppressLint("StaticFieldLeak") // the application context
    private static Account instance;

    private final Context context;
    private final SharedPreferences session, state;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final MutableLiveData<Integer> changes = new MutableLiveData<>();
    private boolean signingIn, syncing, syncAgain;
    private long syncedAt;

    public static Account get(Context context) {
        if (instance == null) instance = new Account(context.getApplicationContext());
        return instance;
    }

    private Account(Context context) {
        this.context = context;
        session = context.getSharedPreferences(FILE_SESSION, Context.MODE_PRIVATE);
        state = context.getSharedPreferences(FILE_STATE, Context.MODE_PRIVATE);
    }

    /** Fires after signing in or out and when favorites or alerts arrived from another phone. */
    public LiveData<Integer> changes() {
        return changes;
    }

    private void notifyChanged() {
        Integer count = changes.getValue();
        changes.setValue(count == null ? 1 : count + 1);
    }

    @Nullable
    private String token() {
        return session.getString(KEY_TOKEN, null);
    }

    public boolean isSignedIn() {
        return token() != null;
    }

    public String name() {
        return state.getString(KEY_NAME, "");
    }

    public String initials() {
        return state.getString(KEY_INITIALS, "");
    }

    public String photo() {
        return state.getString(KEY_PHOTO, "");
    }

    /** "Telegram", "Google" or both. */
    public String providers() {
        return state.getString(KEY_PROVIDERS, "");
    }

    // Signing in and out

    /** Address of the sign-in page. Only this phone can use the code it returns, see {@link #finishSignIn}. */
    public Uri signInPage(String provider) {
        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        String verifier = base64(random);
        // Written at once: the system may end the app while the browser is open.
        saveNow(session.edit().putString(KEY_VERIFIER, verifier));
        return Uri.parse(ApiClient.BASE_URL + "auth/mobile/").buildUpon()
                .appendQueryParameter("app", "exchangerates")
                .appendQueryParameter("provider", provider)
                .appendQueryParameter("challenge", challengeFor(verifier))
                .build();
    }

    private static String challengeFor(String verifier) {
        try {
            return base64(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e); // Every Android has SHA-256.
        }
    }

    private static String base64(byte[] bytes) {
        return Base64.encodeToString(bytes, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
    }

    /** Exchanges the one-time code from the browser for a key, then brings the phone and the account together. */
    public void finishSignIn(String code, ResultListener listener) {
        String verifier = session.getString(KEY_VERIFIER, null);
        // Not asked for by this phone, or the same link was opened again.
        if (verifier == null || signingIn) return;
        signingIn = true;
        JSONObject body = new JSONObject();
        put(body, "code", code);
        put(body, "verifier", verifier);
        put(body, "device", "Exchange Rates: " + Build.MANUFACTURER + " " + Build.MODEL);
        post("api/mobile/token/", null, body, (status, json) -> {
            signingIn = false;
            String token = json.optString("token");
            int uid = json.optInt("uid");
            if (!json.optBoolean("ok") || token.isEmpty() || uid == 0) {
                listener.onResult(status == 0 ? Result.OFFLINE : Result.FAILED);
                return;
            }
            // With another account the old difference means nothing: everything on the phone is new to it.
            if (state.getInt(KEY_OWNER, 0) != uid) saveNow(state.edit().clear().putInt(KEY_OWNER, uid));
            saveNow(session.edit().clear().putString(KEY_TOKEN, token));
            saveProfile(json.optJSONObject("profile"));
            notifyChanged();
            // The user is in even if this first sync fails; the next one repeats it.
            sync(result -> listener.onResult(Result.OK));
        });
    }

    /** Favorites and alerts stay on the phone. */
    public void signOut(ResultListener listener) {
        leave("api/mobile/logout/", false, listener);
    }

    /** Deletes the account and everything in it from the site, not only what belongs to this app. */
    public void delete(ResultListener listener) {
        leave("api/mobile/account/delete/", true, listener);
    }

    private void leave(String path, boolean forget, ResultListener listener) {
        post(path, token(), new JSONObject(), (status, json) -> {
            // 401: the site has already closed this session, which is all that signing out needs.
            boolean done = json.optBoolean("ok") || status == 401 && !forget;
            if (done) {
                if (forget) saveNow(state.edit().clear());
                dropSession();
            } else if (status == 401) {
                dropSession();
            }
            listener.onResult(done ? Result.OK : status == 0 ? Result.OFFLINE : Result.FAILED);
        });
    }

    private void dropSession() {
        saveNow(session.edit().clear());
        syncedAt = 0;
        notifyChanged();
    }

    private void saveProfile(@Nullable JSONObject profile) {
        if (profile == null) return;
        SharedPreferences.Editor editor = state.edit().putString(KEY_NAME, profile.optString("name"))
                .putString(KEY_PHOTO, profile.optString("photo"));
        if (profile.has("initials")) editor.putString(KEY_INITIALS, profile.optString("initials"));
        JSONArray providers = profile.optJSONArray("providers");
        if (providers != null) {
            StringBuilder names = new StringBuilder();
            for (int i = 0; i < providers.length(); i++) {
                names.append(i == 0 ? "" : ", ").append(TELEGRAM.equals(providers.optString(i)) ? "Telegram" : "Google");
            }
            editor.putString(KEY_PROVIDERS, names.toString());
        }
        editor.apply();
    }

    // Favorites and alerts

    /** Syncs if there is something to send, or if the last answer is a few minutes old. */
    public void syncIfNeeded() {
        if (!isSignedIn()) return;
        boolean changed = AppPrefs.hasOwnFavorites(context)
                && (!state.contains(KEY_FAVORITES) || !AppPrefs.getFavorites(context).equals(syncedFavorites()))
                || !new HashSet<>(AppPrefs.getAlerts(context)).equals(new HashSet<>(syncedAlerts()))
                || Messages.seen(context) != state.getInt(KEY_SEEN, 0);
        if (changed || syncedAt == 0 || System.currentTimeMillis() - syncedAt > REFRESH_MS) sync(null);
    }

    private void sync(@Nullable ResultListener listener) {
        String token = token();
        if (syncing) {
            syncAgain = true;
            if (listener != null) listener.onResult(Result.OK);
            return;
        }
        syncing = true;
        Set<String> favorites = AppPrefs.getFavorites(context);
        boolean ownFavorites = AppPrefs.hasOwnFavorites(context);
        List<RateAlert> alerts = AppPrefs.getAlerts(context);
        JSONObject body = new JSONObject();
        if (ownFavorites) {
            Set<String> synced = syncedFavorites();
            put(body, "favorites", change(new JSONArray(SetChange.minus(favorites, synced)),
                    new JSONArray(SetChange.minus(synced, favorites))));
        }
        List<RateAlert> syncedAlerts = syncedAlerts();
        put(body, "alerts", change(toJson(SetChange.minus(alerts, syncedAlerts)),
                toJson(SetChange.minus(syncedAlerts, alerts))));
        put(body, "seen", Messages.seen(context));

        post(PATH_SYNC, token, body, (status, json) -> {
            syncing = false;
            Result result = Result.FAILED;
            JSONObject remote = json.optJSONObject("state");
            if (token != null && token.equals(token())) {
                if (json.optBoolean("ok") && remote != null) {
                    result = Result.OK;
                    saveProfile(json.optJSONObject("profile"));
                    apply(remote, ownFavorites ? favorites : null, alerts);
                } else if (status == 0) {
                    result = Result.OFFLINE;
                } else if (status == 401) {
                    // Closed from the site. Everything stays on the phone.
                    dropSession();
                }
            }
            if (listener != null) listener.onResult(result);
            if (syncAgain) {
                syncAgain = false;
                syncIfNeeded();
            }
        });
    }

    /** {@code sentFavorites} is null if the user had not changed the default list. */
    private void apply(JSONObject remote, @Nullable Set<String> sentFavorites, List<RateAlert> sentAlerts) {
        boolean changed = false;
        SharedPreferences.Editor editor = state.edit();
        JSONArray remoteFavorites = remote.optJSONArray("favorites");
        if (remoteFavorites != null) {
            Set<String> fresh = new HashSet<>();
            for (int i = 0; i < remoteFavorites.length(); i++) fresh.add(remoteFavorites.optString(i));
            Set<String> now = AppPrefs.getFavorites(context);
            Set<String> sent = sentFavorites != null ? sentFavorites
                    // The list was the default one; if it still is, the account's list replaces it.
                    : AppPrefs.hasOwnFavorites(context) ? AppPrefs.defaultFavorites() : now;
            Set<String> merged = SetChange.rebase(fresh, sent, now);
            if (!merged.equals(now) || !AppPrefs.hasOwnFavorites(context)) {
                AppPrefs.setFavorites(context, merged);
                changed = true;
            }
            editor.putStringSet(KEY_FAVORITES, fresh);
        }
        List<RateAlert> fresh = toAlerts(remote.optJSONArray("alerts"));
        List<RateAlert> now = AppPrefs.getAlerts(context);
        Set<RateAlert> merged = SetChange.rebase(fresh, sentAlerts, now);
        if (!merged.equals(new HashSet<>(now))) {
            AppPrefs.setAlerts(context, new ArrayList<>(merged));
            changed = true;
        }
        int seen = remote.optInt("seen");
        if (seen > 0) Messages.setSeen(context, seen);
        editor.putString(KEY_ALERTS, toJson(fresh).toString()).putInt(KEY_SEEN, seen).apply();
        Messages.updateUnread(context);
        syncedAt = System.currentTimeMillis();
        if (changed) {
            List<Response> rates = AppPrefs.getCachedRates(context);
            if (rates != null) RatesWidgetProvider.updateAll(context, rates);
            notifyChanged();
        }
    }

    private Set<String> syncedFavorites() {
        return new HashSet<>(state.getStringSet(KEY_FAVORITES, new HashSet<>()));
    }

    private List<RateAlert> syncedAlerts() {
        try {
            return toAlerts(new JSONArray(state.getString(KEY_ALERTS, "[]")));
        } catch (JSONException e) {
            return new ArrayList<>();
        }
    }

    private static JSONObject change(JSONArray added, JSONArray removed) {
        JSONObject result = new JSONObject();
        put(result, "add", added);
        put(result, "remove", removed);
        return result;
    }

    private static JSONArray toJson(Collection<RateAlert> alerts) {
        JSONArray result = new JSONArray();
        for (RateAlert alert : alerts) {
            JSONObject item = new JSONObject();
            put(item, "ccy", alert.ccy);
            put(item, "above", alert.above);
            put(item, "value", alert.value);
            result.put(item);
        }
        return result;
    }

    private static List<RateAlert> toAlerts(@Nullable JSONArray json) {
        List<RateAlert> result = new ArrayList<>();
        for (int i = 0; json != null && i < json.length(); i++) {
            JSONObject item = json.optJSONObject(i);
            if (item == null || item.optString("ccy").isEmpty() || !(item.optDouble("value") > 0)) continue;
            result.add(new RateAlert(item.optString("ccy"), item.optBoolean("above"), item.optDouble("value")));
        }
        return result;
    }

    // Requests

    private void post(String path, @Nullable String token, JSONObject body, AnswerListener listener) {
        Request.Builder request = new Request.Builder().url(ApiClient.BASE_URL + path)
                .post(RequestBody.create(body.toString(), JSON));
        if (token != null) request.header("Authorization", "Token " + token);
        ApiClient.getHttpClient(context).newCall(request.build()).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                main.post(() -> listener.onAnswer(0, new JSONObject()));
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull okhttp3.Response response) {
                int status = response.code();
                JSONObject json;
                try (okhttp3.Response r = response) {
                    json = new JSONObject(r.body().string());
                } catch (IOException e) {
                    onFailure(call, e);
                    return;
                } catch (JSONException e) {
                    json = new JSONObject(); // An error page of the server.
                }
                JSONObject answer = json;
                main.post(() -> listener.onAnswer(status, answer));
            }
        });
    }

    private static void put(JSONObject json, String key, Object value) {
        try {
            json.put(key, value);
        } catch (JSONException e) {
            throw new IllegalStateException(e); // Only for NaN, which an alert never holds.
        }
    }

    @SuppressLint("ApplySharedPref")
    private static void saveNow(SharedPreferences.Editor editor) {
        editor.commit();
    }
}
