package com.example.girlssafety;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;

import com.example.girlssafety.data.AccountSync;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.ui.AuthForm;
import com.example.girlssafety.ui.BaseActivity;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;

/** Optional sign-in that backs up and restores the account's data. SOS works without it. */
public class LoginActivity extends BaseActivity {
    /** Set before the app is set up: offers to go on without an account. */
    static final String EXTRA_FIRST_RUN = "first_run";
    private static final long RESTORE_LIMIT_MS = 12_000;

    private AuthForm form;
    private AuthForm.Field email, password;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        form = new AuthForm(this, R.string.sign_in, R.string.login_title,
                isFirstRun(this) ? R.string.login_text_first : R.string.login_text, R.id.btn_login, this::signIn);
        email = form.field(R.id.email_layout, text -> emailError(this, text));
        password = form.field(R.id.password_layout,
                text -> text.isEmpty() ? getString(R.string.error_password_empty) : null);
        findViewById(R.id.btn_forgot).setOnClickListener(v ->
                startActivity(new Intent(this, ForgotPasswordActivity.class)
                        .putExtra(ForgotPasswordActivity.EXTRA_EMAIL, email.text().trim())));
        findViewById(R.id.btn_register).setOnClickListener(v -> switchTo(this, RegisterActivity.class));
        offerWithoutAccount(this);
    }

    @Override
    protected boolean keepsClearOfBars() {
        return false;
    }

    private void signIn() {
        form.setBusy(R.string.login_busy);
        // Not tied to the screen being visible: the answer may come while another app is in front.
        FirebaseAuth.getInstance().signInWithEmailAndPassword(email.text().trim(), password.text())
                .addOnCompleteListener(task -> answered(task.getException()));
    }

    /** @param problem null when the user is signed in */
    void answered(Exception problem) {
        if (isDestroyed()) return;
        if (problem == null) {
            form.celebrate(R.string.login_loading);
            openHome(this);
        } else {
            form.setReady();
            password.layout.setError(getString(errorText(problem)));
        }
    }

    static String emailError(Context context, String text) {
        return Patterns.EMAIL_ADDRESS.matcher(text.trim()).matches() ? null : context.getString(R.string.error_email);
    }

    static int errorText(Exception e) {
        if (e instanceof FirebaseNetworkException) return R.string.error_network;
        if (e instanceof FirebaseTooManyRequestsException) return R.string.error_too_many;
        return R.string.error_sign_in;
    }

    static Intent firstRun(Context context, Class<? extends Activity> screen) {
        return new Intent(context, screen).putExtra(EXTRA_FIRST_RUN, true);
    }

    static boolean isFirstRun(Activity activity) {
        return activity.getIntent().getBooleanExtra(EXTRA_FIRST_RUN, false);
    }

    /** Between sign-in and sign-up, without piling the two on top of each other. */
    static void switchTo(Activity from, Class<? extends Activity> screen) {
        from.startActivity(new Intent(from, screen).putExtra(EXTRA_FIRST_RUN, isFirstRun(from)));
        from.finish();
    }

    /** Someone who has just installed the app may need SOS before they want an account. */
    static void offerWithoutAccount(Activity activity) {
        activity.findViewById(R.id.without_account).setVisibility(isFirstRun(activity) ? View.VISIBLE : View.GONE);
        activity.findViewById(R.id.btn_without_account).setOnClickListener(v ->
                activity.startActivity(new Intent(activity, OnboardingActivity.class)));
    }

    /** Loads the account first, so the next screen already shows the user's own contacts. */
    static void openHome(BaseActivity activity) {
        new SafetyStore(activity).setOnboarded();
        openAfterRestore(activity, MainActivity.class);
    }

    static void openAfterRestore(BaseActivity activity, Class<? extends Activity> screen) {
        AccountSync.restore(activity, RESTORE_LIMIT_MS, ok -> {
            if (activity.isDestroyed()) return;
            if (!ok) activity.toast(R.string.restore_later);
            activity.startActivity(new Intent(activity, screen)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK));
            activity.finish();
        });
    }
}
