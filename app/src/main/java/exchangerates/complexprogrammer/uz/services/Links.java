package exchangerates.complexprogrammer.uz.services;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import exchangerates.complexprogrammer.uz.R;

/** Our pages outside the app, the same as in the footer of complexprogrammer.uz. */
public class Links {
    public static final String CHANNEL = "https://t.me/complexprogrammeruzchannel";
    public static final String GROUP = "https://t.me/complexprogrammergroup";
    /** {@code src_} tells the bot's report where the user came from. */
    public static final String BOT = "https://t.me/ComplexProgrammerBot?start=src_exchangerates";
    public static final String YOUTUBE = "https://www.youtube.com/@ComplexProgrammerUz";
    public static final String INSTAGRAM = "https://www.instagram.com/complexprogrammer/";
    public static final String ADVERTISE = "https://complexprogrammer.uz/reklama/";

    /** Telegram, YouTube and Instagram open in their apps where installed, otherwise in the browser. */
    public static void open(Context context, String url) {
        open(context, new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    }

    public static boolean open(Context context, Intent intent) {
        try {
            // In a task of its own, so that the sign-in link finds the app as it was left.
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (ActivityNotFoundException e) {
            return false;
        }
    }

    public static String storeUrl(Context context) {
        return "https://play.google.com/store/apps/details?id=" + context.getPackageName();
    }

    public static void openStorePage(Context context) {
        Intent market = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + context.getPackageName()));
        if (!open(context, market)) open(context, storeUrl(context));
    }

    public static void shareApp(Context context) {
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, context.getString(R.string.share_app_text) + "\n" + storeUrl(context));
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_app)));
    }
}
