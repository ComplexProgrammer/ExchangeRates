package exchangerates.complexprogrammer.uz.ui;

import android.app.Activity;
import android.view.View;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.material.snackbar.Snackbar;
import com.google.android.play.core.appupdate.AppUpdateManager;
import com.google.android.play.core.appupdate.AppUpdateManagerFactory;
import com.google.android.play.core.appupdate.AppUpdateOptions;
import com.google.android.play.core.install.InstallStateUpdatedListener;
import com.google.android.play.core.install.model.AppUpdateType;
import com.google.android.play.core.install.model.InstallStatus;
import com.google.android.play.core.install.model.UpdateAvailability;

import java.util.concurrent.TimeUnit;

import exchangerates.complexprogrammer.uz.R;
import exchangerates.complexprogrammer.uz.services.AppPrefs;

/**
 * Google Play's own "update available" window: the new version downloads in the background, then a message
 * offers to restart. Does nothing in copies that weren't installed from Google Play. Create it in onCreate.
 */
public class AppUpdate implements DefaultLifecycleObserver {
    private static final long ASK_INTERVAL_MS = TimeUnit.DAYS.toMillis(1);

    private final Activity activity;
    private final View messageParent;
    private final ActivityResultLauncher<IntentSenderRequest> launcher;
    private final AppUpdateManager manager;
    private final InstallStateUpdatedListener listener = state -> {
        if (state.installStatus() == InstallStatus.DOWNLOADED) offerRestart();
    };

    public AppUpdate(ComponentActivity activity, View messageParent) {
        this.activity = activity;
        this.messageParent = messageParent;
        launcher = activity.registerForActivityResult(new ActivityResultContracts.StartIntentSenderForResult(), result -> {
        });
        manager = AppUpdateManagerFactory.create(activity);
        manager.registerListener(listener);
        activity.getLifecycle().addObserver(this);
        check();
    }

    private void check() {
        manager.getAppUpdateInfo().addOnSuccessListener(activity, info -> {
            if (info.installStatus() == InstallStatus.DOWNLOADED) {
                offerRestart();
            } else if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
                    && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
                    && System.currentTimeMillis() - AppPrefs.getUpdateAskedAt(activity) >= ASK_INTERVAL_MS) {
                AppPrefs.setUpdateAskedAt(activity, System.currentTimeMillis());
                manager.startUpdateFlowForResult(info, launcher,
                        AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build());
            }
        });
    }

    private void offerRestart() {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        Snackbar.make(messageParent, R.string.update_ready, Snackbar.LENGTH_INDEFINITE)
                .setAction(R.string.update_restart, v -> manager.completeUpdate())
                .show();
    }

    @Override
    public void onDestroy(@NonNull LifecycleOwner owner) {
        manager.unregisterListener(listener);
    }
}
