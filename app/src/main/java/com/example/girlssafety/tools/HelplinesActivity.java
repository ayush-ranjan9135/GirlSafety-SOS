package com.example.girlssafety.tools;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;

import com.example.girlssafety.R;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.Rows;

/** India helplines, stored in the app so they are available offline. */
public class HelplinesActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        setUpToolbar(R.string.helplines_title);
        ViewGroup list = findViewById(R.id.list);
        Rows.text(list, getString(R.string.helplines_intro));
        ViewGroup lines = Rows.card(list);
        line(lines, "112", R.string.help_112, R.string.help_112_text);
        line(lines, "181", R.string.help_181, R.string.help_181_text);
        line(lines, "14490", R.string.help_14490, R.string.help_14490_text);
        line(lines, "1091", R.string.help_1091, R.string.help_1091_text);
        line(lines, "108", R.string.help_108, R.string.help_108_text);
        line(lines, "1098", R.string.help_1098, R.string.help_1098_text);
        line(lines, "1930", R.string.help_1930, R.string.help_1930_text);
        Rows.text(list, getString(R.string.helplines_note));
        Rows.header(list, R.string.report_title);
        Rows.text(list, getString(R.string.report_intro));
        ViewGroup sites = Rows.card(list);
        site(sites, R.string.report_ncw, R.string.report_ncw_text, "https://ncwapps.nic.in/onlinecomplaintsv2/");
        site(sites, R.string.report_cyber, R.string.report_cyber_text, "https://cybercrime.gov.in/");
    }

    private void site(ViewGroup list, int name, int text, String url) {
        Rows.add(list, R.drawable.ic_shield, name, text, v -> open(new Intent(Intent.ACTION_VIEW, Uri.parse(url))));
    }

    private void line(ViewGroup list, String number, int name, int text) {
        Rows.add(list, R.drawable.ic_phone, number + "  " + getString(name), getString(text), v -> dial(number));
    }
}
