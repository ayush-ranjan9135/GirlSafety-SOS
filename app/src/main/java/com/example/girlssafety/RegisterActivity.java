package com.example.girlssafety;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;

import com.example.girlssafety.ui.BaseActivity;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;

public class RegisterActivity extends BaseActivity {
    private static final int MIN_PASSWORD = 8;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);
        setUpToolbar(R.string.create_account);
        findViewById(R.id.tv_login).setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });
        findViewById(R.id.btn_privacy).setOnClickListener(v ->
                startActivity(new Intent(this, PrivacyActivity.class)));
        findViewById(R.id.btn_sign_up).setOnClickListener(v -> register());
    }

    private String text(int id) {
        return String.valueOf(((TextInputEditText) findViewById(id)).getText());
    }

    private void register() {
        TextInputLayout emailLayout = findViewById(R.id.email_layout);
        TextInputLayout passwordLayout = findViewById(R.id.password_layout);
        TextInputLayout confirmLayout = findViewById(R.id.confirm_layout);
        String email = text(R.id.email).trim();
        String password = text(R.id.password);
        boolean emailOk = Patterns.EMAIL_ADDRESS.matcher(email).matches();
        boolean passwordOk = password.length() >= MIN_PASSWORD;
        boolean matches = password.equals(text(R.id.confirm_password));
        emailLayout.setError(emailOk ? null : getString(R.string.error_email));
        passwordLayout.setError(passwordOk ? null : getString(R.string.error_password_short, MIN_PASSWORD));
        confirmLayout.setError(matches ? null : getString(R.string.error_password_match));
        if (!emailOk || !passwordOk || !matches) return;

        Button button = findViewById(R.id.btn_sign_up);
        View progress = findViewById(R.id.progressBar);
        button.setEnabled(false);
        progress.setVisibility(View.VISIBLE);
        FirebaseAuth.getInstance().createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        LoginActivity.openHome(this);
                        return;
                    }
                    button.setEnabled(true);
                    progress.setVisibility(View.INVISIBLE);
                    Exception e = task.getException();
                    if (e instanceof FirebaseAuthWeakPasswordException) {
                        passwordLayout.setError(getString(R.string.error_password_weak));
                    } else if (e instanceof FirebaseAuthUserCollisionException) {
                        emailLayout.setError(getString(R.string.error_email_used));
                    } else if (e instanceof FirebaseNetworkException || e instanceof FirebaseTooManyRequestsException) {
                        emailLayout.setError(getString(LoginActivity.errorText(e)));
                    } else {
                        emailLayout.setError(getString(R.string.error_register));
                    }
                });
    }
}
