package exchangerates.complexprogrammer.uz.ui;

import android.content.Context;
import android.content.res.Resources;
import android.view.View;
import android.widget.FrameLayout;

import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import exchangerates.complexprogrammer.uz.ads.AdManager;

/** Edge-to-edge layout shared by all screens. */
public class Screen {
    private static final int MARGIN_DP = 16;
    private static final int MAX_CONTENT_DP = 720;

    /**
     * Keeps content clear of the system bars, camera cutout and keyboard. The scrolling view runs under
     * the navigation bar unless a banner is there, in which case the banner sits above the bar instead.
     */
    public static void applyInsets(View root, View scroller, @Nullable FrameLayout adContainer) {
        int basePadding = scroller.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            int keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            view.setPadding(bars.left, bars.top, bars.right, 0);
            boolean adShown = adContainer != null && AdManager.updateVisibility(adContainer, keyboard > 0);
            if (adShown) adContainer.setPadding(0, 0, 0, bars.bottom);
            scroller.setPadding(scroller.getPaddingLeft(), scroller.getPaddingTop(), scroller.getPaddingRight(),
                    basePadding + (adShown ? 0 : Math.max(bars.bottom, keyboard)));
            return WindowInsetsCompat.CONSUMED;
        });
    }

    /** Side margin that also keeps content to a readable width on tablets. */
    public static void applySideMargin(View... views) {
        for (View view : views) {
            int side = sideMargin(view.getContext());
            view.setPadding(side, view.getPaddingTop(), side, view.getPaddingBottom());
        }
    }

    private static int sideMargin(Context context) {
        Resources resources = context.getResources();
        int width = resources.getConfiguration().screenWidthDp;
        int side = Math.max(MARGIN_DP, (width - MAX_CONTENT_DP) / 2);
        return Math.round(side * resources.getDisplayMetrics().density);
    }
}
