package exchangerates.complexprogrammer.uz.ads;

import android.app.Activity;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;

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
                    // Off the main thread: initialization reads from disk.
                    Context app = activity.getApplicationContext();
                    new Thread(() -> MobileAds.initialize(app, status -> {
                    })).start();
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
            destroyBanner(container);
            return;
        }
        if (container.getChildCount() > 0) return;
        View parent = (View) container.getParent();
        if (parent.getWidth() == 0) {
            // The width left between cutout and side bars is known only after the first layout.
            parent.post(() -> {
                if (parent.getWidth() > 0) loadBanner(activity, container);
            });
            return;
        }
        try {
            AdSize size = adaptiveSize(activity, container);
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
                    ViewCompat.requestApplyInsets(container);
                }

                @Override
                public void onAdFailedToLoad(@NonNull LoadAdError error) {
                    if (!loaded) banner.setVisibility(View.GONE);
                    ViewCompat.requestApplyInsets(container);
                }
            });
            slot.addView(adView);
            container.addView(banner);
            ViewCompat.requestApplyInsets(container);
            adView.loadAd(new AdRequest.Builder().build());
        } catch (Exception e) {
            destroyBanner(container);
        }
    }

    /**
     * Shows the container only when it holds a usable banner and the keyboard is closed, so a banner never
     * sits between an input field and the keys. Called from the window insets pass; returns the result.
     */
    public static boolean updateVisibility(FrameLayout container, boolean keyboardOpen) {
        boolean show = !keyboardOpen && container.getChildCount() > 0
                && container.getChildAt(0).getVisibility() == View.VISIBLE;
        container.setVisibility(show ? View.VISIBLE : View.GONE);
        return show;
    }

    /** Releases the banner's WebView. Call from onDestroy; safe when the screen never got a layout. */
    public static void destroyBanner(@Nullable FrameLayout container) {
        if (container == null) return;
        FrameLayout slot = container.findViewById(R.id.banner_slot);
        if (slot != null && slot.getChildAt(0) instanceof AdView) ((AdView) slot.getChildAt(0)).destroy();
        container.removeAllViews();
        container.setVisibility(View.GONE);
        ViewCompat.requestApplyInsets(container);
    }

    private static boolean isActivityDead(Activity activity) {
        return activity.isFinishing() || activity.isDestroyed();
    }

    private static AdSize adaptiveSize(Activity activity, FrameLayout container) {
        View parent = (View) container.getParent();
        int available = parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight();
        int widthDp = (int) (available / activity.getResources().getDisplayMetrics().density);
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
