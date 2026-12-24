package com.example.girlssafety;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;

import com.example.girlssafety.data.AccountSync;
import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.ui.BaseActivity;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;

/** Optional sign-in that backs up and restores the account's data. SOS works without it. */
public class LoginActivity extends BaseActivity {
    private static final long RESTORE_LIMIT_MS = 12_000;

    private TextInputEditText emailEditText, passwordEditText;
    private TextInputLayout emailLayout, passwordLayout;
    private Button loginButton;
    private View progressBar;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        setUpToolbar(R.string.sign_in);
        mAuth = FirebaseAuth.getInstance();
        emailEditText = findViewById(R.id.email);
        passwordEditText = findViewById(R.id.password);
        emailLayout = findViewById(R.id.email_layout);
        passwordLayout = findViewById(R.id.password_layout);
        loginButton = findViewById(R.id.btn_login);
        progressBar = findViewById(R.id.progressBar);

        loginButton.setOnClickListener(v -> signIn());
        findViewById(R.id.btn_forgot).setOnClickListener(v ->
                startActivity(new Intent(this, ForgotPasswordActivity.class)
                        .putExtra(ForgotPasswordActivity.EXTRA_EMAIL, String.valueOf(emailEditText.getText()).trim())));
        findViewById(R.id.btn_register).setOnClickListener(v -> {
            startActivity(new Intent(this, RegisterActivity.class));
            finish();
        });
    }

    private String validEmail() {
        String email = String.valueOf(emailEditText.getText()).trim();
        boolean valid = Patterns.EMAIL_ADDRESS.matcher(email).matches();
        emailLayout.setError(valid ? null : getString(R.string.error_email));
        return valid ? email : null;
    }

    private void signIn() {
        String email = validEmail();
        String password = String.valueOf(passwordEditText.getText());
        passwordLayout.setError(password.isEmpty() ? getString(R.string.error_password_empty) : null);
        if (email == null || password.isEmpty()) return;
        setBusy(true);
        mAuth.signInWithEmailAndPassword(email, password).addOnCompleteListener(this, task -> {
            if (task.isSuccessful()) {
                openHome(this);
            } else {
                setBusy(false);
                passwordLayout.setError(getString(errorText(task.getException())));
            }
        });
    }

    private void setBusy(boolean busy) {
        progressBar.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        loginButton.setEnabled(!busy);
    }

    static int errorText(Exception e) {
        if (e instanceof FirebaseNetworkException) return R.string.error_network;
        if (e instanceof FirebaseTooManyRequestsException) return R.string.error_too_many;
        return R.string.error_sign_in;
    }

    /** Loads the account first, so the next screen already shows the user's own contacts. */
    static void openHome(BaseActivity activity) {
        new SafetyStore(activity).setOnboarded();
        AccountSync.restore(activity, RESTORE_LIMIT_MS, ok -> {
            if (activity.isDestroyed()) return;
            if (!ok) activity.toast(R.string.restore_later);
            activity.startActivity(new Intent(activity, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK));
            activity.finish();
        });
    }
}
