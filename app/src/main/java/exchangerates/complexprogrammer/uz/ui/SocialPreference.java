package exchangerates.complexprogrammer.uz.ui;

import android.content.Context;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import exchangerates.complexprogrammer.uz.R;
import exchangerates.complexprogrammer.uz.services.Links;

/** The settings card with a chip for each of our pages. */
public class SocialPreference extends Preference {
    private static final int[] CHIPS = {R.id.social_channel, R.id.social_group, R.id.social_bot, R.id.social_youtube,
            R.id.social_instagram, R.id.social_advertise};
    private static final String[] URLS = {Links.CHANNEL, Links.GROUP, Links.BOT, Links.YOUTUBE,
            Links.INSTAGRAM, Links.ADVERTISE};

    public SocialPreference(@NonNull Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.pref_social);
        setSelectable(false);
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        for (int i = 0; i < CHIPS.length; i++) {
            String url = URLS[i];
            holder.findViewById(CHIPS[i]).setOnClickListener(v -> Links.open(getContext(), url));
        }
    }
}
