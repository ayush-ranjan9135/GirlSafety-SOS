package com.example.girlssafety;

import android.os.Bundle;
import android.view.ViewGroup;

import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.Rows;

/** Plain-language privacy summary and limits, available offline. */
public class PrivacyActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        setUpToolbar(R.string.privacy_title);
        ViewGroup list = findViewById(R.id.list);
        ViewGroup card = Rows.card(list);
        Rows.addExpandable(card, R.drawable.ic_lock, R.string.privacy_phone, getString(R.string.privacy_phone_text));
        Rows.addExpandable(card, R.drawable.ic_sms, R.string.privacy_sent, getString(R.string.privacy_sent_text));
        Rows.addExpandable(card, R.drawable.ic_person, R.string.privacy_account, getString(R.string.privacy_account_text));
        Rows.addExpandable(card, R.drawable.ic_shield, R.string.privacy_never, getString(R.string.privacy_never_text));
        Rows.addExpandable(card, R.drawable.ic_error, R.string.privacy_limits, getString(R.string.privacy_limits_text));
    }
}
