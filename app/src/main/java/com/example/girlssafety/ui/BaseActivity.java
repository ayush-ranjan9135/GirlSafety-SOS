package com.example.girlssafety.ui;

import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.girlssafety.R;
import com.google.android.material.appbar.MaterialToolbar;

/** Edge-to-edge drawing, toolbar with back and quick exit, and shared intents. */
public abstract class BaseActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
    }

    /** False for a screen that draws behind the system bars and makes its own room for them. */
    protected boolean keepsClearOfBars() {
        return true;
    }

    /** False with very large text or a very narrow screen, where extras would squeeze the words. */
    public boolean hasRoom() {
        Configuration screen = getResources().getConfiguration();
        return screen.screenWidthDp >= 340 && screen.fontScale < 1.3f;
    }

    protected boolean isNight() {
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    @Override
    public void setContentView(int layout) {
        super.setContentView(layout);
        if (!keepsClearOfBars()) return;
        View root = ((ViewGroup) findViewById(android.R.id.content)).getChildAt(0);
        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            v.setPadding(left + bars.left, top + bars.top, right + bars.right, bottom + bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    protected MaterialToolbar setUpToolbar(int title) {
        return setUpToolbar(findViewById(R.id.toolbar), title);
    }

    public MaterialToolbar setUpToolbar(MaterialToolbar toolbar, int title) {
        toolbar.setTitle(title);
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        toolbar.setOnMenuItemClickListener(item -> {
            quickExit();
            return true;
        });
        View scroll = ((View) toolbar.getParent()).findViewById(R.id.scroll);
        if (scroll != null) liftOnScroll(toolbar, scroll);
        return toolbar;
    }

    /** One of the main tabs: a larger title and no back arrow. */
    public void setUpTab(MaterialToolbar toolbar, int title) {
        setUpToolbar(toolbar, title).setNavigationIcon(null);
        if (hasRoom()) toolbar.setTitleTextAppearance(this, R.style.Text_Headline_Tab);
    }

    /** The bar rises above the page once the page moves under it. */
    private void liftOnScroll(View toolbar, View scroll) {
        toolbar.setBackgroundColor(ContextCompat.getColor(this, R.color.background));
        float density = getResources().getDisplayMetrics().density;
        scroll.setOnScrollChangeListener((v, x, y, oldX, oldY) ->
                toolbar.setElevation(4 * density * Math.min(1, y / (32 * density))));
    }

    /** Leaves a neutral page on screen and removes the app from recent apps. */
    public void quickExit() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=weather"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (android.content.ActivityNotFoundException e) {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));
        }
        finishAndRemoveTask();
    }

    /** Opens the dialler with the number filled in. Works offline and without the call permission. */
    public void dial(String number) {
        open(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)));
    }

    public void openAppSettings() {
        open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", getPackageName(), null)));
    }

    /** @return false when no installed app can handle the intent */
    public boolean open(Intent intent) {
        try {
            startActivity(intent);
            return true;
        } catch (android.content.ActivityNotFoundException e) {
            toast(R.string.no_app_for_action);
            return false;
        }
    }

    public void toast(int message) {
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_LONG).show();
    }
}
