package com.example.girlssafety.ui;

import android.content.res.ColorStateList;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.girlssafety.Contact;
import com.example.girlssafety.R;

import java.util.Locale;

/** A colored circle with the person's initial. The color follows the number, so it stays when the list is sorted. */
public final class Avatar {
    private static final int[] BACK = {R.color.avatar_1, R.color.avatar_2, R.color.avatar_3, R.color.avatar_4};
    private static final int[] TEXT = {R.color.on_avatar_1, R.color.on_avatar_2, R.color.on_avatar_3,
            R.color.on_avatar_4};

    private Avatar() {
    }

    public static void show(TextView view, Contact contact) {
        String label = contact.getLabel();
        view.setText(contact.getName().isEmpty() ? "#"
                : label.substring(0, label.offsetByCodePoints(0, 1)).toUpperCase(Locale.getDefault()));
        int color = Math.floorMod(contact.getPhoneNumber().hashCode(), BACK.length);
        view.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(view.getContext(), BACK[color])));
        view.setTextColor(ContextCompat.getColor(view.getContext(), TEXT[color]));
    }
}
