package exchangerates.complexprogrammer.uz;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import androidx.annotation.Nullable;

import exchangerates.complexprogrammer.uz.services.Account;
import exchangerates.complexprogrammer.uz.services.LocaleHelper;
import exchangerates.complexprogrammer.uz.ui.AccountSheet;

/** Has no screen: takes exchangerates://auth?code=... from the sign-in page and returns to the settings. */
public class AuthActivity extends Activity {
    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Uri link = getIntent().getData();
        String code = link != null && link.isHierarchical() ? link.getQueryParameter("code") : null;
        if (code != null) {
            Account.get(this).finishSignIn(code, result ->
                    AccountSheet.report(LocaleHelper.localized(getApplicationContext()), result, R.string.signed_in));
        }
        startActivities(new Intent[]{
                new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                new Intent(this, SettingsActivity.class)});
        finish();
    }
}
