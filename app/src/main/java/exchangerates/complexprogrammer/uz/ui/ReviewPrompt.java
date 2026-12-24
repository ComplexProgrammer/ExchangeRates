package exchangerates.complexprogrammer.uz.ui;

import android.app.Activity;

import com.google.android.play.core.review.ReviewManager;
import com.google.android.play.core.review.ReviewManagerFactory;

import java.util.concurrent.TimeUnit;

import exchangerates.complexprogrammer.uz.services.AppPrefs;

/** Asks regular users for a rating inside the app. Google Play decides whether the card really appears. */
public class ReviewPrompt {
    static final int MIN_OPENED = 10;
    static final long INTERVAL_MS = TimeUnit.DAYS.toMillis(60);

    static boolean isGoodMoment(int currenciesOpened, long sinceLastAskMs) {
        return currenciesOpened >= MIN_OPENED && sinceLastAskMs >= INTERVAL_MS;
    }

    /** Call when the user comes back from a currency: nothing is interrupted then. */
    public static void askIfGoodMoment(Activity activity) {
        long now = System.currentTimeMillis();
        if (!isGoodMoment(AppPrefs.getCurrenciesOpened(activity), now - AppPrefs.getReviewAskedAt(activity))) return;
        AppPrefs.setReviewAskedAt(activity, now);
        ReviewManager manager = ReviewManagerFactory.create(activity);
        manager.requestReviewFlow().addOnSuccessListener(activity, info -> {
            if (!activity.isFinishing() && !activity.isDestroyed()) manager.launchReviewFlow(activity, info);
        });
    }
}
