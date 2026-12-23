package com.example.girlssafety.ui;

import android.content.res.ColorStateList;
import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.transition.TransitionSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;

import com.example.girlssafety.R;
import com.google.android.material.materialswitch.MaterialSwitch;

/** Builds the app's standard list rows, so every list looks and reads the same. */
public final class Rows {
    private Rows() {
    }

    public static View add(ViewGroup list, int icon, CharSequence title, CharSequence subtitle,
                           View.OnClickListener onClick) {
        View row = LayoutInflater.from(list.getContext()).inflate(R.layout.row_action, list, false);
        ((ImageView) row.findViewById(R.id.row_icon)).setImageResource(icon);
        ((TextView) row.findViewById(R.id.row_title)).setText(title);
        setSubtitle(row, subtitle);
        if (onClick == null) {
            row.setBackground(null);
            row.setClickable(false);
            row.setFocusable(false);
            row.findViewById(R.id.row_end).setVisibility(View.GONE);
        } else {
            row.setOnClickListener(onClick);
        }
        list.addView(row);
        return row;
    }

    public static View add(ViewGroup list, int icon, int title, int subtitle, View.OnClickListener onClick) {
        return add(list, icon, list.getContext().getString(title),
                subtitle == 0 ? null : list.getContext().getString(subtitle), onClick);
    }

    public static void setSubtitle(View row, CharSequence subtitle) {
        TextView view = row.findViewById(R.id.row_subtitle);
        view.setText(subtitle);
        view.setVisibility(subtitle == null || subtitle.length() == 0 ? View.GONE : View.VISIBLE);
    }

    public static void setIcon(View row, int icon, int color) {
        ImageView view = row.findViewById(R.id.row_icon);
        view.setImageResource(icon);
        int tint = ContextCompat.getColor(row.getContext(), color);
        view.setImageTintList(ColorStateList.valueOf(tint));
        view.setBackgroundTintList(ColorStateList.valueOf(ColorUtils.setAlphaComponent(tint, 0x24)));
    }

    /** A card that groups the rows added to it. */
    public static ViewGroup card(ViewGroup list) {
        View card = LayoutInflater.from(list.getContext()).inflate(R.layout.row_card, list, false);
        list.addView(card);
        return card.findViewById(R.id.card_rows);
    }

    /** A row that opens to show more text. */
    public static View addExpandable(ViewGroup list, int icon, int title, CharSequence text) {
        View item = LayoutInflater.from(list.getContext()).inflate(R.layout.row_expandable, list, false);
        list.addView(item);
        ViewGroup holder = item.findViewById(R.id.expand_row);
        TextView body = item.findViewById(R.id.expand_text);
        body.setText(text);
        View row = add(holder, icon, title, 0, v -> {
        });
        ImageView arrow = row.findViewById(R.id.row_end);
        arrow.setImageResource(R.drawable.ic_expand);
        ViewCompat.setStateDescription(row, row.getContext().getString(R.string.collapsed));
        row.setOnClickListener(v -> {
            boolean open = body.getVisibility() != View.VISIBLE;
            if (Motion.isOn()) {
                ViewGroup page = (ViewGroup) list.getRootView();
                TransitionManager.beginDelayedTransition(page, new AutoTransition().setDuration(200)
                        .setOrdering(TransitionSet.ORDERING_TOGETHER));
                arrow.animate().rotation(open ? 180 : 0).setDuration(200).start();
            } else {
                arrow.setRotation(open ? 180 : 0);
            }
            body.setVisibility(open ? View.VISIBLE : View.GONE);
            ViewCompat.setStateDescription(row, row.getContext().getString(open
                    ? R.string.expanded : R.string.collapsed));
        });
        return row;
    }

    public interface OnToggle {
        void changed(boolean on);
    }

    /** The whole row toggles, giving a large target; screen readers hear one switch, not two items. */
    public static void addSwitch(ViewGroup list, int icon, int title, int subtitle, boolean on, OnToggle listener) {
        View row = add(list, icon, title, subtitle, v -> {
        });
        row.findViewById(R.id.row_end).setVisibility(View.GONE);
        MaterialSwitch toggle = row.findViewById(R.id.row_switch);
        toggle.setVisibility(View.VISIBLE);
        toggle.setChecked(on);
        describe(row, on);
        row.setOnClickListener(v -> {
            toggle.toggle();
            describe(row, toggle.isChecked());
            listener.changed(toggle.isChecked());
        });
    }

    private static void describe(View row, boolean on) {
        ViewCompat.setStateDescription(row, row.getContext().getString(on ? R.string.on : R.string.off));
    }

    public static void header(ViewGroup list, int title) {
        TextView view = (TextView) LayoutInflater.from(list.getContext())
                .inflate(R.layout.row_header, list, false);
        view.setText(title);
        ViewCompat.setAccessibilityHeading(view, true);
        list.addView(view);
    }

    public static void text(ViewGroup list, CharSequence text) {
        TextView view = (TextView) LayoutInflater.from(list.getContext()).inflate(R.layout.row_text, list, false);
        view.setText(text);
        list.addView(view);
    }
}
