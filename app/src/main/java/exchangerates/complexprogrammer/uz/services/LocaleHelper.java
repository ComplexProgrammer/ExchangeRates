package exchangerates.complexprogrammer.uz.services;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import java.util.Locale;

import exchangerates.complexprogrammer.uz.R;

/** Per-app language on top of AppCompat's locale API, which also covers Android 12 and below. */
public class LocaleHelper {

    public static void setLanguage(Context context, String tag) {
        AppPrefs.get(context).edit().putString(AppPrefs.KEY_LANGUAGE, tag).apply();
        AppCompatDelegate.setApplicationLocales("system".equals(tag)
                ? LocaleListCompat.getEmptyLocaleList()
                : LocaleListCompat.forLanguageTags(tag));
    }

    /**
     * Locale of the resources the context shows. Numbers, dates and currency names follow it, so they
     * never disagree with the texts, even when the device language is not one the app is translated to.
     */
    public static Locale getLocale(Context context) {
        return Locale.forLanguageTag(context.getString(R.string.lang_tag));
    }

    /** The current choice in the form used by preferences.xml, including one made in system settings. */
    public static String getLanguage(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return AppPrefs.getLanguage(context);
        Locale locale = AppCompatDelegate.getApplicationLocales().get(0);
        if (locale == null) return "system";
        return "Cyrl".equals(locale.getScript()) ? "uz-Cyrl" : locale.getLanguage();
    }

    /** Which API name field to show: "uz", "uzc", "ru" or "en". */
    public static String getContentLanguage(Context context) {
        Locale locale = getLocale(context);
        switch (locale.getLanguage()) {
            case "uz":
                return "Cyrl".equals(locale.getScript()) ? "uzc" : "uz";
            case "ru":
                return "ru";
            default:
                return "en";
        }
    }

    /**
     * A context whose resources follow the chosen language. Needed outside activities
     * (notifications, widget), where AppCompat does not apply the per-app locale.
     */
    public static Context localized(Context context) {
        // Android 13+ applies the per-app language to every context itself.
        String tag = AppPrefs.getLanguage(context);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU || "system".equals(tag)) return context;
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(Locale.forLanguageTag(tag));
        return context.createConfigurationContext(config);
    }
}
