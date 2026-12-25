package com.example.girlssafety;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import com.example.girlssafety.ui.AuthForm;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.StrengthView;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;

public class RegisterActivity extends BaseActivity {
    private AuthForm form;
    private AuthForm.Field email, password, confirm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);
        form = new AuthForm(this, R.string.create_account, R.string.register_title, R.string.register_text,
                R.id.btn_sign_up, this::register);
        email = form.field(R.id.email_layout, text -> LoginActivity.emailError(this, text));
        password = form.field(R.id.password_layout, text -> text.length() >= StrengthView.MIN_LENGTH ? null
                : getString(R.string.error_password_short, StrengthView.MIN_LENGTH));
        confirm = form.field(R.id.confirm_layout, text -> !text.isEmpty() && text.equals(password.text()) ? null
                : getString(R.string.error_password_match));
        password.input.addTextChangedListener(new Typed(this::showStrength));
        confirm.input.addTextChangedListener(new Typed(this::showMatch));
        findViewById(R.id.tv_login).setOnClickListener(v -> LoginActivity.switchTo(this, LoginActivity.class));
        findViewById(R.id.btn_privacy).setOnClickListener(v ->
                startActivity(new Intent(this, PrivacyActivity.class)));
        LoginActivity.offerWithoutAccount(this);
    }

    @Override
    protected boolean keepsClearOfBars() {
        return false;
    }

    private void showStrength() {
        StrengthView bars = findViewById(R.id.strength);
        boolean typed = !password.text().isEmpty();
        int score = StrengthView.score(password.text());
        bars.setVisibility(typed ? View.VISIBLE : View.GONE);
        bars.setScore(score);
        password.layout.setHelperText(getString(typed ? StrengthView.text(score) : R.string.password_help));
        showMatch();
    }

    /** Says that they differ as soon as that is certain, not after the first letter. */
    private void showMatch() {
        String again = confirm.text();
        boolean matches = confirm.isOk();
        confirm.layout.setHelperText(matches ? getString(R.string.passwords_match) : null);
        if (!matches && !again.isEmpty() && !password.text().startsWith(again)) {
            confirm.layout.setError(getString(R.string.error_password_match));
        } else if (confirm.layout.getError() != null) {
            confirm.layout.setError(null);
        }
    }

    private void register() {
        form.setBusy(R.string.register_busy);
        FirebaseAuth.getInstance().createUserWithEmailAndPassword(email.text().trim(), password.text())
                .addOnCompleteListener(task -> answered(task.getException()));
    }

    /** @param problem null when the account exists and the user is signed in */
    void answered(Exception problem) {
        if (isDestroyed()) return;
        if (problem == null) {
            form.celebrate(R.string.register_done);
            // A new account on a new phone still needs a name and the permissions for SOS.
            if (LoginActivity.isFirstRun(this)) LoginActivity.openAfterRestore(this, OnboardingActivity.class);
            else LoginActivity.openHome(this);
            return;
        }
        form.setReady();
        if (problem instanceof FirebaseAuthWeakPasswordException) {
            password.layout.setError(getString(R.string.error_password_weak));
        } else if (problem instanceof FirebaseAuthUserCollisionException) {
            email.layout.setError(getString(R.string.error_email_used));
        } else if (problem instanceof FirebaseNetworkException
                || problem instanceof FirebaseTooManyRequestsException) {
            email.layout.setError(getString(LoginActivity.errorText(problem)));
        } else {
            email.layout.setError(getString(R.string.error_register));
        }
    }

    private static final class Typed implements android.text.TextWatcher {
        private final Runnable then;

        Typed(Runnable then) {
            this.then = then;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }

        @Override
        public void afterTextChanged(android.text.Editable s) {
            then.run();
        }
    }
}
