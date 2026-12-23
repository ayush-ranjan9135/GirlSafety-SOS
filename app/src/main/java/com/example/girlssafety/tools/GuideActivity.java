package com.example.girlssafety.tools;

import android.os.Bundle;
import android.view.ViewGroup;

import com.example.girlssafety.R;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.Rows;

/** Short practical advice, readable offline. */
public class GuideActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        setUpToolbar(R.string.guide_title);
        ViewGroup list = findViewById(R.id.list);
        ViewGroup card = Rows.card(list);
        Rows.addExpandable(card, R.drawable.ic_person, R.string.guide_followed, getString(R.string.guide_followed_text));
        Rows.addExpandable(card, R.drawable.ic_map, R.string.guide_ride, getString(R.string.guide_ride_text));
        Rows.addExpandable(card, R.drawable.ic_home, R.string.guide_home, getString(R.string.guide_home_text));
        Rows.addExpandable(card, R.drawable.ic_language, R.string.guide_online, getString(R.string.guide_online_text));
        Rows.addExpandable(card, R.drawable.ic_hospital, R.string.guide_after, getString(R.string.guide_after_text));
        Rows.text(list, getString(R.string.guide_note));
    }
}
