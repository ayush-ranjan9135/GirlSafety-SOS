package com.example.girlssafety;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.Looper;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.ui.StrengthView;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Sign-in and sign-up on the real screens. Firebase's answers are handed in, so no real account is ever touched. */
@RunWith(RobolectricTestRunner.class)
public class AuthTest {
    private final List<ActivityController<?>> screens = new ArrayList<>();
    private Application app;

    @Before
    public void start() {
        app = RuntimeEnvironment.getApplication();
        FakeFirebase.start(app);
    }

    /** Voice SOS counts the open screens, so none may stay open for the next test. */
    @After
    public void closeScreens() {
        for (ActivityController<?> screen : screens) {
            if (screen.get().isDestroyed()) continue;
            if (((androidx.lifecycle.LifecycleOwner) screen.get()).getLifecycle().getCurrentState()
                    .isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) screen.pause().stop();
            screen.destroy();
        }
    }

    private <T extends Activity> T open(Class<T> screen, boolean firstRun) {
        ActivityController<T> opened = Robolectric.buildActivity(screen,
                new Intent().putExtra(LoginActivity.EXTRA_FIRST_RUN, firstRun)).setup();
        screens.add(opened);
        return opened.get();
    }

    private static EditText type(Activity screen, int id, String text) {
        EditText field = screen.findViewById(id);
        field.setText(text);
        return field;
    }

    private static String error(Activity screen, int id) {
        CharSequence error = ((TextInputLayout) screen.findViewById(id)).getError();
        return error == null ? null : error.toString();
    }

    private static String help(Activity screen, int id) {
        CharSequence help = ((TextInputLayout) screen.findViewById(id)).getHelperText();
        return help == null ? null : help.toString();
    }

    private static String buttonText(Activity screen, int id) {
        return ((TextView) screen.findViewById(id)).getText().toString();
    }

    private String started() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        Intent next = shadowOf(app).getNextStartedActivity();
        return next == null ? null : next.getComponent().getShortClassName();
    }

    @Test
    public void nextOnTheKeyboardGoesFromFieldToField() {
        RegisterActivity register = open(RegisterActivity.class, false);
        int[] fields = {R.id.email, R.id.password, R.id.confirm_password};
        register.findViewById(fields[0]).requestFocus();
        for (int i = 0; i < 2; i++) {
            ((EditText) register.findViewById(fields[i])).onEditorAction(EditorInfo.IME_ACTION_NEXT);
            assertTrue(register.findViewById(fields[i + 1]).isFocused());
        }
        register.findViewById(fields[0]).requestFocus();
        for (int i = 0; i < 2; i++) {
            for (int action : new int[]{KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP}) {
                register.findViewById(fields[i]).dispatchKeyEvent(new KeyEvent(action, KeyEvent.KEYCODE_ENTER));
            }
            assertTrue("Enter on a real keyboard", register.findViewById(fields[i + 1]).isFocused());
        }
    }

    @Test
    public void signInShowsEveryProblemAndSendsNothing() {
        LoginActivity login = open(LoginActivity.class, false);
        type(login, R.id.email, "priya@");
        login.findViewById(R.id.btn_login).performClick();
        assertEquals(app.getString(R.string.error_email), error(login, R.id.email_layout));
        assertEquals(app.getString(R.string.error_password_empty), error(login, R.id.password_layout));
        assertEquals(app.getString(R.string.sign_in), buttonText(login, R.id.btn_login));
        type(login, R.id.email, "priya@example.com");
        assertNull("The message goes as soon as it is no longer true", error(login, R.id.email_layout));
    }

    @Test
    public void anEmailIsCheckedAfterTypingNotWhileTyping() {
        LoginActivity login = open(LoginActivity.class, false);
        EditText email = login.findViewById(R.id.email);
        email.requestFocus();
        email.setText("priya");
        assertNull(error(login, R.id.email_layout));
        login.findViewById(R.id.password).requestFocus();
        assertEquals(app.getString(R.string.error_email), error(login, R.id.email_layout));
    }

    @Test
    public void signInSaysItIsWorkingAndRecoversFromEachError() {
        LoginActivity login = open(LoginActivity.class, false);
        type(login, R.id.email, " priya@example.com ");
        type(login, R.id.password, "secret-1").onEditorAction(EditorInfo.IME_ACTION_DONE);
        assertEquals(app.getString(R.string.login_busy), buttonText(login, R.id.btn_login));
        assertFalse(login.findViewById(R.id.btn_register).isEnabled());
        Object[][] answers = {
                {new FirebaseAuthInvalidCredentialsException("ERROR_INVALID_CREDENTIAL", "x"), R.string.error_sign_in},
                {new FirebaseNetworkException("offline"), R.string.error_network},
                {new FirebaseTooManyRequestsException("slow down"), R.string.error_too_many}};
        for (Object[] answer : answers) {
            login.answered((Exception) answer[0]);
            assertEquals(app.getString((int) answer[1]), error(login, R.id.password_layout));
            assertEquals(app.getString(R.string.sign_in), buttonText(login, R.id.btn_login));
            assertTrue(login.findViewById(R.id.btn_register).isEnabled());
        }
        assertNull(started());
    }

    @Test
    public void signInOpensHome() {
        LoginActivity login = open(LoginActivity.class, false);
        login.answered(null);
        assertEquals(".MainActivity", started());
        assertTrue(new SafetyStore(app).onboarded());
        assertTrue(login.isFinishing());
    }

    @Test
    public void forgotPasswordTakesTheEmailAlong() {
        LoginActivity login = open(LoginActivity.class, false);
        type(login, R.id.email, "priya@example.com");
        login.findViewById(R.id.btn_forgot).performClick();
        Intent next = shadowOf(app).getNextStartedActivity();
        assertEquals(".ForgotPasswordActivity", next.getComponent().getShortClassName());
        assertEquals("priya@example.com", next.getStringExtra(ForgotPasswordActivity.EXTRA_EMAIL));
    }

    @Test
    public void passwordsAreHiddenAndCanBeShown() {
        for (Class<? extends Activity> screen : new Class[]{LoginActivity.class, RegisterActivity.class}) {
            Activity open = open(screen, false);
            EditText password = open.findViewById(R.id.password);
            assertEquals(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, password.getInputType());
            assertTrue(password.getTransformationMethod() instanceof android.text.method.PasswordTransformationMethod);
            open.findViewById(R.id.password_layout)
                    .findViewById(com.google.android.material.R.id.text_input_end_icon).performClick();
            assertNull(password.getTransformationMethod());
        }
    }

    @Test
    public void signUpChecksEveryFieldBeforeSending() {
        RegisterActivity register = open(RegisterActivity.class, false);
        register.findViewById(R.id.btn_sign_up).performClick();
        assertEquals(app.getString(R.string.error_email), error(register, R.id.email_layout));
        assertEquals(app.getString(R.string.error_password_short, 8), error(register, R.id.password_layout));
        assertEquals(app.getString(R.string.error_password_match), error(register, R.id.confirm_layout));
        assertEquals(app.getString(R.string.create_account), buttonText(register, R.id.btn_sign_up));
    }

    @Test
    public void signUpComparesThePasswordsWhileTyping() {
        RegisterActivity register = open(RegisterActivity.class, false);
        type(register, R.id.password, "mango-tree-42");
        type(register, R.id.confirm_password, "mango");
        assertNull("Still typing the same", error(register, R.id.confirm_layout));
        type(register, R.id.confirm_password, "mangi");
        assertEquals(app.getString(R.string.error_password_match), error(register, R.id.confirm_layout));
        type(register, R.id.confirm_password, "mango-tree-42");
        assertNull(error(register, R.id.confirm_layout));
        assertEquals(app.getString(R.string.passwords_match), help(register, R.id.confirm_layout));
        type(register, R.id.password, "mango-tree-43");
        assertEquals("A later change of the first one counts too",
                app.getString(R.string.error_password_match), error(register, R.id.confirm_layout));
    }

    @Test
    public void strengthIsAHintAndTheRuleIsTheLength() {
        assertEquals(StrengthView.SHORT, StrengthView.score("Ab1!xyz"));
        assertEquals(StrengthView.WEAK, StrengthView.score("password2026"));
        assertEquals(StrengthView.WEAK, StrengthView.score("aaaaaaaaaaaaaaaa"));
        assertEquals(StrengthView.WEAK, StrengthView.score("mangotre"));
        assertEquals(StrengthView.FAIR, StrengthView.score("mangotreelamp"));
        assertEquals(StrengthView.STRONG, StrengthView.score("Mango-tree-42"));
        assertEquals(StrengthView.STRONG, StrengthView.score("आम का पेड़ और दीपक 42"));
        RegisterActivity register = open(RegisterActivity.class, false);
        View bars = register.findViewById(R.id.strength);
        assertEquals(View.GONE, bars.getVisibility());
        type(register, R.id.password, "mangotre");
        assertEquals(View.VISIBLE, bars.getVisibility());
        assertEquals(app.getString(R.string.strength_weak), help(register, R.id.password_layout));
        type(register, R.id.email, "priya@example.com");
        type(register, R.id.confirm_password, "mangotre");
        register.findViewById(R.id.btn_sign_up).performClick();
        assertEquals("Eight letters are allowed, as before",
                app.getString(R.string.register_busy), buttonText(register, R.id.btn_sign_up));
    }

    @Test
    public void signUpExplainsEachAnswer() {
        RegisterActivity register = open(RegisterActivity.class, false);
        register.answered(new FirebaseAuthUserCollisionException("ERROR_EMAIL_ALREADY_IN_USE", "x"));
        assertEquals(app.getString(R.string.error_email_used), error(register, R.id.email_layout));
        register.answered(new FirebaseAuthWeakPasswordException("ERROR_WEAK_PASSWORD", "x", "x"));
        assertEquals(app.getString(R.string.error_password_weak), error(register, R.id.password_layout));
        register.answered(new FirebaseNetworkException("offline"));
        assertEquals(app.getString(R.string.error_network), error(register, R.id.email_layout));
        register.answered(new IllegalStateException());
        assertEquals(app.getString(R.string.error_register), error(register, R.id.email_layout));
        assertNull(started());
    }

    @Test
    public void aNewAccountOnANewPhoneGoesOnToTheSetup() {
        open(RegisterActivity.class, true).answered(null);
        assertEquals(".OnboardingActivity", started());
        assertFalse(new SafetyStore(app).onboarded());
        open(RegisterActivity.class, false).answered(null);
        assertEquals(".MainActivity", started());
    }

    @Test
    public void nobodyNeedsAnAccount() {
        for (Class<? extends Activity> screen : new Class[]{LoginActivity.class, RegisterActivity.class}) {
            assertEquals(View.GONE, open(screen, false).findViewById(R.id.without_account).getVisibility());
            Activity first = open(screen, true);
            assertEquals(View.VISIBLE, first.findViewById(R.id.without_account).getVisibility());
            first.findViewById(R.id.btn_without_account).performClick();
            assertEquals(".OnboardingActivity", started());
        }
    }

    @Test
    public void switchingBetweenTheTwoKeepsTheFirstStart() {
        open(LoginActivity.class, true).findViewById(R.id.btn_register).performClick();
        Intent next = shadowOf(app).getNextStartedActivity();
        assertEquals(".RegisterActivity", next.getComponent().getShortClassName());
        assertTrue(next.getBooleanExtra(LoginActivity.EXTRA_FIRST_RUN, false));
        open(RegisterActivity.class, false).findViewById(R.id.tv_login).performClick();
        next = shadowOf(app).getNextStartedActivity();
        assertEquals(".LoginActivity", next.getComponent().getShortClassName());
        assertFalse(next.getBooleanExtra(LoginActivity.EXTRA_FIRST_RUN, true));
    }

    @Test
    public void theSetupKeepsANameThatCameWithTheAccount() {
        new SafetyStore(app).saveProfile("Priya", "", "", false);
        Activity setup = open(OnboardingActivity.class, true);
        assertEquals("Priya", ((TextView) setup.findViewById(R.id.name)).getText().toString());
        setup.findViewById(R.id.btn_next).performClick();
        setup.findViewById(R.id.btn_next).performClick();
        assertEquals("Priya", new SafetyStore(app).name());
    }
}
