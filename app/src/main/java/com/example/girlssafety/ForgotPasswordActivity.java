package com.example.girlssafety;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.SystemClock;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import com.example.girlssafety.ui.BaseActivity;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;

/** Asks Firebase to email a reset link. The new password is chosen on the web page behind that link. */
public class ForgotPasswordActivity extends BaseActivity {
    static final String EXTRA_EMAIL = "email";
    /** On top of Firebase's own limits, so impatient taps do not fill an inbox. */
    private static final long PAUSE_MS = 60_000;

    private static long nextAllowedAt;

    private TextInputLayout emailLayout;
    private TextInputEditText email;
    private Button send;
    private View progress;
    private CountDownTimer pause;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);
        setUpToolbar(R.string.forgot_password);
        emailLayout = findViewById(R.id.email_layout);
        email = findViewById(R.id.email);
        send = findViewById(R.id.btn_send_link);
        progress = findViewById(R.id.progressBar);
        if (savedInstanceState == null) email.setText(getIntent().getStringExtra(EXTRA_EMAIL));
        send.setOnClickListener(v -> send());
        findViewById(R.id.btn_back_to_sign_in).setOnClickListener(v -> finish());
        waitBeforeNext();
    }

    private void send() {
        String address = String.valueOf(email.getText()).trim();
        boolean valid = Patterns.EMAIL_ADDRESS.matcher(address).matches();
        emailLayout.setError(valid ? null : getString(R.string.error_email));
        if (!valid) return;
        send.setEnabled(false);
        progress.setVisibility(View.VISIBLE);
        FirebaseAuth.getInstance().sendPasswordResetEmail(address).addOnCompleteListener(this, task -> {
            progress.setVisibility(View.INVISIBLE);
            send.setEnabled(true);
            int problem = task.isSuccessful() ? 0 : problem(task.getException());
            if (problem != 0) {
                emailLayout.setError(getString(problem));
                return;
            }
            // Same answer whether or not the account exists, so the form cannot be used to look people up.
            TextView sent = findViewById(R.id.sent_text);
            sent.setText(getString(R.string.reset_sent_text, address));
            findViewById(R.id.sent).setVisibility(View.VISIBLE);
            nextAllowedAt = SystemClock.elapsedRealtime() + PAUSE_MS;
            waitBeforeNext();
        });
    }

    /** @return the error to show, or 0 for "no such account", which must look the same as success */
    static int problem(Exception e) {
        if (e instanceof FirebaseAuthInvalidUserException) return 0;
        if (e instanceof FirebaseNetworkException || e instanceof FirebaseTooManyRequestsException) {
            return LoginActivity.errorText(e);
        }
        return R.string.error_reset;
    }

    private void waitBeforeNext() {
        long left = nextAllowedAt - SystemClock.elapsedRealtime();
        if (left <= 0) return;
        send.setEnabled(false);
        pause = new CountDownTimer(left, 1000) {
            @Override
            public void onTick(long ms) {
                send.setText(getString(R.string.reset_again_in, (ms + 999) / 1000));
            }

            @Override
            public void onFinish() {
                send.setEnabled(true);
                send.setText(R.string.reset_again);
            }
        }.start();
    }

    @Override
    protected void onDestroy() {
        if (pause != null) pause.cancel();
        super.onDestroy();
    }
}
