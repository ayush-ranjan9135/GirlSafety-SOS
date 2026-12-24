package com.example.girlssafety.ui;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.girlssafety.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Asks for one group of permissions and offers app settings when Android will no longer show the prompt. */
public final class PermissionRequester {
    private final BaseActivity activity;
    private final ActivityResultLauncher<String[]> launcher;
    private Runnable after;
    private String[] asked;
    private boolean couldExplain;

    /** Create in onCreate, before the activity starts. */
    public PermissionRequester(BaseActivity activity) {
        this.activity = activity;
        launcher = activity.registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                    boolean granted = false;
                    for (String p : asked == null ? new String[0] : asked) granted |= has(activity, p);
                    // No prompt before or after means Android refused without asking the user.
                    if (!granted && asked != null && !couldExplain
                            && !activity.shouldShowRequestPermissionRationale(asked[0])) {
                        offerSettings();
                    }
                    Runnable next = after;
                    after = null;
                    if (next != null) next.run();
                });
    }

    public void sms(Runnable after) {
        // Android 8.0 also needs the phone permission before it lets an app send SMS.
        request(after, Build.VERSION.SDK_INT == Build.VERSION_CODES.O
                ? new String[]{Manifest.permission.SEND_SMS, Manifest.permission.READ_PHONE_STATE}
                : new String[]{Manifest.permission.SEND_SMS});
    }

    public void location(Runnable after) {
        request(after, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION);
    }

    public void microphone(Runnable after) {
        request(after, Manifest.permission.RECORD_AUDIO);
    }

    public void notifications(Runnable after) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            request(after, Manifest.permission.POST_NOTIFICATIONS);
        } else {
            offerSettings();
        }
    }

    private void request(Runnable after, String... permissions) {
        this.after = after;
        asked = permissions;
        couldExplain = activity.shouldShowRequestPermissionRationale(permissions[0]);
        launcher.launch(permissions);
    }

    private void offerSettings() {
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.permission_blocked_title)
                .setMessage(R.string.permission_blocked_text)
                .setPositiveButton(R.string.open_settings, (d, w) -> activity.openAppSettings())
                .setNegativeButton(R.string.not_now, null)
                .show();
    }

    public static boolean has(AppCompatActivity activity, String permission) {
        return ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED;
    }
}
