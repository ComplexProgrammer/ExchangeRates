package exchangerates.complexprogrammer.uz.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import exchangerates.complexprogrammer.uz.R;
import exchangerates.complexprogrammer.uz.services.Account;
import exchangerates.complexprogrammer.uz.services.Links;

/** Signing in with Telegram or Google, or the account the user is in. */
public class AccountSheet {

    public static void show(Activity activity) {
        Account account = Account.get(activity);
        BottomSheetDialog sheet = new BottomSheetDialog(activity);
        sheet.setContentView(account.isSignedIn() ? R.layout.sheet_account : R.layout.sheet_sign_in);
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        sheet.getBehavior().setSkipCollapsed(true);
        if (account.isSignedIn()) bindProfile(activity, account, sheet);
        else bindSignIn(activity, account, sheet);
        sheet.show();
    }

    private static void bindSignIn(Activity activity, Account account, BottomSheetDialog sheet) {
        onClick(sheet, R.id.sign_in_telegram, () -> openSignIn(activity, account, Account.TELEGRAM));
        onClick(sheet, R.id.sign_in_google, () -> openSignIn(activity, account, Account.GOOGLE));
    }

    private static void openSignIn(Activity activity, Account account, String provider) {
        if (!Links.open(activity, new Intent(Intent.ACTION_VIEW, account.signInPage(provider)))) {
            Toast.makeText(activity, R.string.no_browser, Toast.LENGTH_LONG).show();
        }
    }

    private static void bindProfile(Activity activity, Account account, BottomSheetDialog sheet) {
        ((TextView) sheet.findViewById(R.id.name)).setText(account.name());
        ((TextView) sheet.findViewById(R.id.providers)).setText(account.providers());
        ((TextView) sheet.findViewById(R.id.initials)).setText(account.initials());
        RemoteImage.load(sheet.findViewById(R.id.photo), account.photo());
        onClick(sheet, R.id.sign_out, () -> account.signOut(result -> report(activity, result, R.string.signed_out)));
        onClick(sheet, R.id.delete_account, () -> new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.delete_account)
                .setMessage(R.string.delete_account_text)
                .setPositiveButton(R.string.delete, (dialog, which) ->
                        account.delete(result -> report(activity, result, R.string.account_deleted)))
                .setNegativeButton(R.string.cancel, null)
                .show());
    }

    private static void onClick(BottomSheetDialog sheet, int id, Runnable action) {
        View view = sheet.findViewById(id);
        if (view != null) view.setOnClickListener(v -> {
            sheet.dismiss();
            action.run();
        });
    }

    /** The screen may be gone by the time the site answers, hence the application context. */
    public static void report(Context context, Account.Result result, int doneText) {
        int text = result == Account.Result.OK ? doneText
                : result == Account.Result.OFFLINE ? R.string.no_internet_is_available : R.string.account_failed;
        Toast.makeText(context.getApplicationContext(), context.getString(text), Toast.LENGTH_LONG).show();
    }
}
