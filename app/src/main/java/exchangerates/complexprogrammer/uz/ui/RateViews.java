package exchangerates.complexprogrammer.uz.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import exchangerates.complexprogrammer.uz.R;
import exchangerates.complexprogrammer.uz.models.Response;
import exchangerates.complexprogrammer.uz.services.Flags;
import exchangerates.complexprogrammer.uz.services.Formatters;
import exchangerates.complexprogrammer.uz.services.LocaleHelper;

/** Binding shared by the list, the main screen and the detail screen. */
public class RateViews {

    /** Change pill: the arrow keeps the direction readable without color. */
    static void bindChange(TextView view, Response rate, int textColor, int backgroundColor) {
        Context context = view.getContext();
        view.setText(Formatters.change(context, rate));
        view.setTextColor(textColor);
        ViewCompat.setBackgroundTintList(view, ColorStateList.valueOf(backgroundColor));
        Drawable icon = AppCompatResources.getDrawable(context, Formatters.trendIcon(rate.getDiffValue()));
        if (icon != null) {
            icon = icon.mutate();
            int size = Math.round(view.getTextSize() * 1.2f);
            icon.setBounds(0, 0, size, size);
            icon.setTint(textColor);
        }
        view.setCompoundDrawablesRelative(icon, null, null, null);
    }

    /** Fills view_hero.xml found under {@code root}. */
    public static void bindHero(View root, Response rate) {
        Context context = root.getContext();
        String name = rate.getName(LocaleHelper.getContentLanguage(context));
        Flags.load(root.findViewById(R.id.hero_flag), rate.getCcy());
        ((TextView) root.findViewById(R.id.hero_nominal)).setText(Formatters.nominal(rate));
        ((TextView) root.findViewById(R.id.hero_name)).setText(name);
        ((TextView) root.findViewById(R.id.hero_rate)).setText(Formatters.moneyWithUnit(context, rate.getRateValue()));
        double diff = rate.getDiffValue();
        int color = diff > 0 ? R.color.hero_up : diff < 0 ? R.color.hero_down : R.color.hero_text;
        bindChange(root.findViewById(R.id.hero_diff), rate, ContextCompat.getColor(context, color),
                ContextCompat.getColor(context, R.color.hero_pill));
        root.findViewById(R.id.hero).setContentDescription(context.getString(R.string.row_description,
                Formatters.nominal(rate), name, Formatters.money(context, rate.getRateValue()),
                Formatters.change(context, rate)));
    }
}
