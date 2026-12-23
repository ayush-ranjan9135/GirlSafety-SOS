package com.example.girlssafety.ui;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.example.girlssafety.R;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;

/** A bottom sheet with a title and a few actions, within reach of the thumb. */
public final class Sheet {
    private final BottomSheetDialog dialog;
    private final ViewGroup list;

    public Sheet(Activity activity, CharSequence title) {
        dialog = new BottomSheetDialog(activity);
        View view = activity.getLayoutInflater().inflate(R.layout.sheet, null);
        ((TextView) view.findViewById(R.id.sheet_title)).setText(title);
        list = view.findViewById(R.id.sheet_list);
        dialog.setContentView(view);
        dialog.getBehavior().setSkipCollapsed(true);
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
    }

    public Sheet add(int icon, int title, CharSequence subtitle, Runnable action) {
        View row = Rows.add(list, icon, list.getContext().getString(title), subtitle, v -> {
            dialog.dismiss();
            action.run();
        });
        row.findViewById(R.id.row_end).setVisibility(View.GONE);
        return this;
    }

    public void show() {
        dialog.show();
    }
}
