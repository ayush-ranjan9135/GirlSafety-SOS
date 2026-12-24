package com.example.girlssafety;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.girlssafety.data.SafetySession;
import com.example.girlssafety.sos.SessionActivity;
import com.example.girlssafety.tools.EvidenceActivity;
import com.example.girlssafety.tools.FakeCallActivity;
import com.example.girlssafety.tools.GuideActivity;
import com.example.girlssafety.tools.HelplinesActivity;
import com.example.girlssafety.tools.NearbyActivity;
import com.example.girlssafety.tools.SirenActivity;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.Motion;
import com.example.girlssafety.ui.Rows;
import com.google.android.material.card.MaterialCardView;

/** Every safety tool, grouped by when it helps. */
public class ToolsFragment extends Fragment {
    private BaseActivity host;
    private ViewGroup list;
    private ViewGroup group;
    private boolean wide;
    private int tileColor;
    private int iconColor;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup parent, @Nullable Bundle state) {
        return inflater.inflate(R.layout.activity_list, parent, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        host = (BaseActivity) requireActivity();
        host.setUpTab(view.findViewById(R.id.toolbar), R.string.tools_title);
        list = view.findViewById(R.id.list);
        // Two cards side by side need room for their words; otherwise the same tools become a list.
        wide = host.hasRoom();

        group(R.string.tools_before, R.color.avatar_1, R.color.on_avatar_1);
        tool(R.drawable.ic_timer, R.string.checkin_title, R.string.checkin_row,
                SessionActivity.intent(host, SafetySession.CHECK_IN));
        tool(R.drawable.ic_location, R.string.share_title, R.string.share_row,
                SessionActivity.intent(host, SafetySession.SHARE));
        third(R.drawable.ic_map, R.string.journey_title, R.string.journey_row,
                SessionActivity.intent(host, SafetySession.JOURNEY));
        group(R.string.tools_now, R.color.avatar_2, R.color.on_avatar_2);
        tool(R.drawable.ic_call_incoming, R.string.fake_call_title, R.string.fake_call_row, FakeCallActivity.class);
        tool(R.drawable.ic_volume, R.string.siren_title, R.string.siren_row, SirenActivity.class);
        third(R.drawable.ic_mic, R.string.evidence_title, R.string.evidence_row, new Intent(host, EvidenceActivity.class));
        group(R.string.tools_help, R.color.avatar_3, R.color.on_avatar_3);
        tool(R.drawable.ic_map, R.string.nearby_title, R.string.nearby_row, NearbyActivity.class);
        tool(R.drawable.ic_phone, R.string.helplines_title, R.string.helplines_row, HelplinesActivity.class);
        Rows.header(list, R.string.tools_more);
        ViewGroup more = Rows.card(list);
        Rows.add(more, R.drawable.ic_book, R.string.guide_title, R.string.guide_row,
                v -> startActivity(new Intent(host, GuideActivity.class)));
        Rows.add(more, R.drawable.ic_share, R.string.share_app, 0, v -> shareApp());
        if (state == null) Motion.enter(list);
    }

    private void group(int title, int tile, int icon) {
        tileColor = tile;
        iconColor = icon;
        Rows.header(list, title);
        if (wide) {
            LinearLayout pair = new LinearLayout(host);
            pair.setBaselineAligned(false);
            pair.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
            pair.setDividerDrawable(AppCompatResources.getDrawable(host, R.drawable.space_8));
            int side = getResources().getDimensionPixelSize(R.dimen.page_side);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            size.setMargins(side, 0, side, getResources().getDimensionPixelSize(R.dimen.gap));
            list.addView(pair, size);
            group = pair;
        } else {
            group = Rows.card(list);
        }
    }

    private void tool(int icon, int title, int text, Class<?> screen) {
        tool(icon, title, text, new Intent(host, screen));
    }

    private void tool(int icon, int title, int text, Intent screen) {
        if (!wide) {
            color(Rows.add(group, icon, title, text, v -> startActivity(screen)).findViewById(R.id.row_icon));
            return;
        }
        View card = getLayoutInflater().inflate(R.layout.item_feature, group, false);
        ImageView tile = card.findViewById(R.id.feature_icon);
        tile.setImageResource(icon);
        int front = ContextCompat.getColor(host, iconColor);
        tile.setImageTintList(ColorStateList.valueOf(front));
        ((MaterialCardView) card).setCardBackgroundColor(ContextCompat.getColor(host, tileColor));
        TextView name = card.findViewById(R.id.feature_title);
        TextView about = card.findViewById(R.id.feature_text);
        name.setText(title);
        about.setText(text);
        name.setTextColor(front);
        about.setTextColor(front);
        card.setOnClickListener(v -> startActivity(screen));
        group.addView(card);
    }

    /** The cards come in pairs, so the third tool of a group is a row below them. */
    private void third(int icon, int title, int text, Intent screen) {
        if (wide) group = Rows.card(list);
        color(Rows.add(group, icon, title, text, v -> startActivity(screen)).findViewById(R.id.row_icon));
    }

    private void color(ImageView tile) {
        tile.setImageTintList(AppCompatResources.getColorStateList(host, iconColor));
        tile.setBackgroundTintList(AppCompatResources.getColorStateList(host, tileColor));
    }

    private void shareApp() {
        host.open(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.app_name))
                .putExtra(Intent.EXTRA_TEXT, getString(R.string.share_app_text,
                        "https://play.google.com/store/apps/details?id=" + host.getPackageName())), null));
    }
}
