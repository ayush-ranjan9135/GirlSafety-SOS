package com.example.girlssafety;

import android.os.Bundle;
import android.view.ViewGroup;

import com.example.girlssafety.data.SafetyStore;
import com.example.girlssafety.data.SosHistory;
import com.example.girlssafety.sos.GuardService;
import com.example.girlssafety.ui.BaseActivity;
import com.example.girlssafety.ui.Rows;

import java.text.DateFormat;
import java.util.Date;
import java.util.List;

/** When an SOS was started, how, and what became of it. */
public class HistoryActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        setUpToolbar(R.string.history_title);
        build();
    }

    private void build() {
        SafetyStore store = new SafetyStore(this);
        ViewGroup list = findViewById(R.id.list);
        list.removeAllViews();
        List<SosHistory.Entry> entries = store.history();
        Rows.text(list, getString(entries.isEmpty() ? R.string.history_empty : R.string.history_intro));
        DateFormat format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
        ViewGroup card = entries.isEmpty() ? list : Rows.card(list);
        for (SosHistory.Entry e : entries) {
            boolean widget = GuardService.SOURCE_WIDGET.equals(e.source);
            int icon = widget ? R.drawable.ic_grid : GuardService.SOURCE_VOICE.equals(e.source) ? R.drawable.ic_mic
                    : GuardService.SOURCE_VOLUME.equals(e.source) ? R.drawable.ic_volume
                    : GuardService.SOURCE_BUTTON.equals(e.source) ? R.drawable.ic_shield : R.drawable.ic_timer;
            int how = widget ? R.string.history_widget : GuardService.SOURCE_VOICE.equals(e.source) ? R.string.voice_title
                    : GuardService.SOURCE_VOLUME.equals(e.source) ? R.string.history_volume
                    : GuardService.SOURCE_BUTTON.equals(e.source) ? R.string.history_button : R.string.history_check_in;
            Rows.add(card, icon, format.format(new Date(e.time)), getString(how) + ". "
                    + (e.cancelled ? getString(R.string.history_cancelled)
                    : getString(R.string.sent_title, e.reached, e.total)
                    + (e.seen == 0 ? "" : ". " + getString(R.string.history_seen, e.seen))), null);
        }
        if (!entries.isEmpty()) {
            Rows.add(Rows.card(list), R.drawable.ic_delete, R.string.history_clear, 0, v -> {
                store.clearHistory();
                build();
            });
        }
    }
}
