package com.example.girlssafety.ui;

import android.graphics.Rect;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.girlssafety.R;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.progressindicator.CircularProgressIndicatorSpec;
import com.google.android.material.progressindicator.IndeterminateDrawable;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * What sign-in and sign-up share: the town above the form, fields that check themselves, and a button that shows it is
 * working. One more window lights up for each field that is filled in correctly. Knows nothing about accounts.
 */
public final class AuthForm {
    /** Returns the message to show, or null when the text is fine. */
    public interface Check {
        String error(String text);
    }

    public final class Field {
        public final TextInputLayout layout;
        public final EditText input;
        private final Check check;

        private Field(int layoutId, Check check) {
            layout = host.findViewById(layoutId);
            input = layout.getEditText();
            this.check = check;
            input.setOnFocusChangeListener((v, focused) -> {
                layout.setActivated(focused);
                if (focused) reveal();
                // Complain only after the user has left the field, never while they are still typing it.
                if (!focused && input.length() > 0) showError();
            });
            // A message has appeared below the field.
            layout.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
                if (input.isFocused() && oldB > oldT && b - t > oldB - oldT) reveal();
            });
            input.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    for (Field field : fields) if (field.layout.getError() != null) field.recheck();
                    updateLights();
                }
            });
        }

        public String text() {
            return input.getText().toString();
        }

        public boolean isOk() {
            return check.error(text()) == null;
        }

        private void showError() {
            layout.setError(check.error(text()));
        }

        /** Shows the message below the field too, not only the line with the cursor. */
        private void reveal() {
            layout.post(() -> layout.requestRectangleOnScreen(
                    new Rect(0, 0, layout.getWidth(), layout.getHeight() + dp(16)), !Motion.isOn()));
        }

        /** Takes a message away as soon as it is no longer true. */
        private void recheck() {
            if (input.length() == 0) layout.setError(null);
            else showError();
        }
    }

    private static final int FIRST_LIGHTS = 5;
    private static final int LIGHTS_PER_FIELD = 4;
    private static final int ALL_LIGHTS = 200;

    private final BaseActivity host;
    private final List<Field> fields = new ArrayList<>();
    private final MaterialButton button;
    private final CharSequence buttonText;
    private final SkyView sky;
    private boolean busy;

    public AuthForm(BaseActivity host, int bar, int title, int text, int buttonId, Runnable submit) {
        this.host = host;
        button = host.findViewById(buttonId);
        buttonText = button.getText();
        sky = host.findViewById(R.id.sky);
        ((TextView) host.findViewById(R.id.auth_title)).setText(title);
        ((TextView) host.findViewById(R.id.auth_text)).setText(text);
        button.setOnClickListener(v -> {
            if (!busy && isOk()) submit.run();
        });
        setUpBar(bar);
        makeRoom();
        sky.setLights(FIRST_LIGHTS);
        Motion.enter(host.findViewById(R.id.auth_form));
    }

    public Field field(int layoutId, Check check) {
        Field field = new Field(layoutId, check);
        fields.add(field);
        field.input.setOnEditorActionListener((v, action, event) -> {
            int next = fields.indexOf(field) + 1;
            // A real keyboard tells when Enter goes down and when it comes up. Moving on too early would hand the
            // second message to the next field.
            if (event != null && event.getAction() == android.view.KeyEvent.ACTION_DOWN) return true;
            // Android's own "next" would stop at the eye symbol of the password field.
            if (next < fields.size()) fields.get(next).input.requestFocus();
            else button.performClick();
            return true;
        });
        return field;
    }

    /** The bar is clear over the picture and gets the color of the sky once the form moves under it. */
    private void setUpBar(int title) {
        MaterialToolbar toolbar = host.setUpToolbar(host.findViewById(R.id.toolbar), title);
        int white = ContextCompat.getColor(host, R.color.on_hero);
        toolbar.setTitleTextColor(white);
        toolbar.setNavigationIconTint(white);
        toolbar.getMenu().getItem(0).getIcon().mutate().setTint(white);
        toolbar.setTitle(null);
        View bar = host.findViewById(R.id.auth_bar);
        View greeting = host.findViewById(R.id.auth_greeting);
        ScrollView scroll = host.findViewById(R.id.auth_scroll);
        scroll.setOnScrollChangeListener((v, x, y, oldX, oldY) -> {
            float gone = Math.min(1, y / (float) Math.max(1, greeting.getHeight() - greeting.getPaddingBottom()
                    - greeting.getPaddingTop()));
            bar.setBackgroundColor(ColorUtils.setAlphaComponent(sky.topColor(), Math.round(255 * gone)));
            CharSequence shown = gone == 1 ? host.getString(title) : null;
            if (!android.text.TextUtils.equals(shown, toolbar.getTitle())) toolbar.setTitle(shown);
        });
    }

    private int dp(int value) {
        return Math.round(value * host.getResources().getDisplayMetrics().density);
    }

    /** Keeps clear of the system bars and, while the keyboard is open, leaves the room to the form. */
    private void makeRoom() {
        View scroll = host.findViewById(R.id.auth_scroll);
        View bar = host.findViewById(R.id.auth_bar);
        View greeting = host.findViewById(R.id.auth_greeting);
        View text = host.findViewById(R.id.auth_text);
        WindowCompat.getInsetsController(host.getWindow(), scroll).setAppearanceLightStatusBars(false);
        int side = greeting.getPaddingLeft();
        android.util.TypedValue barSize = new android.util.TypedValue();
        host.getTheme().resolveAttribute(android.R.attr.actionBarSize, barSize, true);
        int barHeight = android.util.TypedValue.complexToDimensionPixelSize(barSize.data,
                host.getResources().getDisplayMetrics());
        greeting.setPadding(side, barHeight, side, greeting.getPaddingBottom());
        ViewCompat.setOnApplyWindowInsetsListener((View) scroll.getParent(), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            Insets keyboard = insets.getInsets(WindowInsetsCompat.Type.ime());
            boolean typing = keyboard.bottom > bars.bottom;
            bar.setPadding(bars.left, bars.top, bars.right, 0);
            greeting.setPadding(side + bars.left, bars.top + barHeight, side + bars.right, dp(typing ? 72 : 112));
            text.setVisibility(typing ? View.GONE : View.VISIBLE);
            View form = host.findViewById(R.id.auth_form);
            form.setPadding(side + bars.left, form.getPaddingTop(), side + bars.right, form.getPaddingBottom());
            // The page ends above the keyboard. Padding inside the scroll view would not do: it scrolls the active
            // field into its full height, padding included.
            v.setPadding(0, 0, 0, typing ? keyboard.bottom : 0);
            scroll.setPadding(0, 0, 0, typing ? 0 : bars.bottom);
            if (typing) for (Field field : fields) if (field.input.isFocused()) field.reveal();
            return WindowInsetsCompat.CONSUMED;
        });
    }

    private void updateLights() {
        int ok = 0;
        for (Field field : fields) if (field.input.length() > 0 && field.isOk()) ok++;
        sky.setLights(FIRST_LIGHTS + LIGHTS_PER_FIELD * ok);
    }

    /** Shows every problem at once and puts the cursor in the first field that has one. */
    private boolean isOk() {
        Field wrong = null;
        for (Field field : fields) {
            field.showError();
            if (wrong == null && !field.isOk()) wrong = field;
        }
        if (wrong != null) {
            wrong.input.requestFocus();
            wrong.reveal();
        }
        return wrong == null;
    }

    /** The button says what is happening. Everything else waits, so nothing is sent twice. */
    public void setBusy(int text) {
        busy = true;
        button.setText(text);
        if (Motion.isOn() && button.getIcon() == null) {
            CircularProgressIndicatorSpec spec = new CircularProgressIndicatorSpec(host, null);
            spec.indicatorSize = dp(20);
            spec.trackThickness = dp(2);
            spec.indicatorInset = 0;
            spec.indicatorColors = new int[]{MaterialColors.getColor(button,
                    com.google.android.material.R.attr.colorOnPrimary)};
            button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
            button.setIcon(IndeterminateDrawable.createCircularDrawable(host, spec));
        }
        button.announceForAccessibility(host.getString(text));
        setOthersEnabled(false);
    }

    public void setReady() {
        busy = false;
        button.setText(buttonText);
        button.setIcon(null);
        setOthersEnabled(true);
    }

    /** Signed in: every window lights up while the account loads. */
    public void celebrate(int text) {
        setBusy(text);
        sky.setLights(ALL_LIGHTS);
        ((TextView) host.findViewById(R.id.auth_title)).setText(text);
    }

    private void setOthersEnabled(boolean on) {
        ViewGroup form = host.findViewById(R.id.auth_form);
        for (int i = 0; i < form.getChildCount(); i++) {
            View child = form.getChildAt(i);
            if (child != button) child.setEnabled(on);
        }
        host.findViewById(R.id.btn_without_account).setEnabled(on);
    }
}
