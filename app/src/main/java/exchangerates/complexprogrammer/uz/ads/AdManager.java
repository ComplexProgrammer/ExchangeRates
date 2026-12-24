package exchangerates.complexprogrammer.uz.ads;

import android.app.Activity;
import android.content.Context;
import android.util.DisplayMetrics;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdListener;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;

import java.util.concurrent.TimeUnit;

import exchangerates.complexprogrammer.uz.R;
import exchangerates.complexprogrammer.uz.services.AppPrefs;

/**
 * Single place for ad policy, so ads stay predictable for users:
 * - nothing is requested before consent is resolved;
 * - the only automatic ad is one labelled banner at the bottom of a screen, away from controls;
 * - no full-screen ad is ever shown on navigation or on return to the app;
 * - banners use the refresh rate set in the AdMob console (no manual reload loops);
 * - a rewarded video turns all ads off for 24 hours.
 */
public class AdManager {
    private static final String BANNER_ID = "ca-app-pub-7773722896374259/6894028173";
    private static final String REWARDED_ID = "ca-app-pub-7773722896374259/5549680626";

    private static final long AD_FREE_DURATION_MS = TimeUnit.HOURS.toMillis(24);

    private static boolean initialized;
    private static RewardedAd rewarded;
    private static boolean loadingRewarded;

    /** Resolves consent (UMP) and initializes the SDK once. {@code onReady} runs only if ads may be requested. */
    public static void init(Activity activity, Runnable onReady) {
        if (activity == null || isActivityDead(activity)) return;
        ConsentManager.gather(activity, () -> {
            if (isActivityDead(activity)) return;
            if (!initialized) {
                initialized = true;
                try {
                    MobileAds.initialize(activity.getApplicationContext(), status -> {
                    });
                } catch (Exception ignored) {
                }
            }
            if (!isActivityDead(activity) && onReady != null) {
                onReady.run();
            }
        });
    }

    public static boolean isReady() {
        return initialized;
    }

    public static boolean isAdFree(Context context) {
        return System.currentTimeMillis() < AppPrefs.getAdFreeUntil(context);
    }

    // Banner

    public static void loadBanner(Activity activity, FrameLayout container) {
        if (activity == null || container == null || isActivityDead(activity)) return;
        if (!initialized || isAdFree(activity)) {
            container.removeAllViews();
            container.setVisibility(View.GONE);
            return;
        }
        if (container.getChildCount() > 0) return;
        try {
            container.setVisibility(View.VISIBLE);
            AdSize size = adaptiveSize(activity);
            View banner = LayoutInflater.from(activity).inflate(R.layout.view_banner, container, false);
            FrameLayout slot = banner.findViewById(R.id.banner_slot);
            // The height is reserved up front, so a late ad cannot push controls under the user's finger.
            slot.setMinimumHeight(size.getHeightInPixels(activity));
            AdView adView = new AdView(activity);
            adView.setAdUnitId(BANNER_ID);
            adView.setAdSize(size);
            adView.setAdListener(new AdListener() {
                private boolean loaded;

                @Override
                public void onAdLoaded() {
                    loaded = true;
                    banner.setVisibility(View.VISIBLE);
                }

                @Override
                public void onAdFailedToLoad(@NonNull LoadAdError error) {
                    if (!loaded) banner.setVisibility(View.GONE);
                }
            });
            slot.addView(adView);
            container.addView(banner);
            adView.loadAd(new AdRequest.Builder().build());
        } catch (Exception e) {
            container.setVisibility(View.GONE);
        }
    }

    /** Hides the banner while the keyboard is open, so it never sits between the input fields and the keys. */
    public static void hideBannerWithKeyboard(Activity activity, FrameLayout container) {
        ViewCompat.setOnApplyWindowInsetsListener(activity.getWindow().getDecorView(), (view, insets) -> {
            boolean keyboard = insets.isVisible(WindowInsetsCompat.Type.ime());
            container.setVisibility(keyboard || container.getChildCount() == 0 ? View.GONE : View.VISIBLE);
            return ViewCompat.onApplyWindowInsets(view, insets);
        });
    }

    private static boolean isActivityDead(Activity activity) {
        return activity.isFinishing() || (android.os.Build.VERSION.SDK_INT >= 17 && activity.isDestroyed());
    }

    private static AdSize adaptiveSize(Activity activity) {
        DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
        int widthDp = (int) (metrics.widthPixels / metrics.density);
        return AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, widthDp);
    }

    // Rewarded: "24 hours without ads"

    public static void preloadRewarded(Context context) {
        if (!initialized || rewarded != null || loadingRewarded) return;
        loadingRewarded = true;
        RewardedAd.load(context.getApplicationContext(), REWARDED_ID, new AdRequest.Builder().build(),
                new RewardedAdLoadCallback() {
                    @Override
                    public void onAdLoaded(@NonNull RewardedAd ad) {
                        loadingRewarded = false;
                        rewarded = ad;
                    }

                    @Override
                    public void onAdFailedToLoad(@NonNull LoadAdError error) {
                        loadingRewarded = false;
                        rewarded = null;
                    }
                });
    }

    /** Returns false when no video is loaded yet. */
    public static boolean showRewardedForAdFree(Activity activity, Runnable onRewarded) {
        RewardedAd ad = rewarded;
        if (ad == null) {
            preloadRewarded(activity);
            return false;
        }
        rewarded = null;
        ad.show(activity, reward -> {
            AppPrefs.setAdFreeUntil(activity, System.currentTimeMillis() + AD_FREE_DURATION_MS);
            onRewarded.run();
        });
        return true;
    }
}
