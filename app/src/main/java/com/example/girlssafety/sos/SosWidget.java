package com.example.girlssafety.sos;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;

import com.example.girlssafety.R;
import com.example.girlssafety.SplashActivity;
import com.example.girlssafety.data.SafetySession;
import com.example.girlssafety.data.SafetyStore;

/** Home screen widget: an SOS button, and what is running now. It shows no names and no places. */
public class SosWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        manager.updateAppWidget(ids, views(context));
    }

    /** Called whenever an SOS, timer, journey or share starts, changes or ends. */
    public static void update(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        if (manager == null) return;
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, SosWidget.class));
        if (ids != null && ids.length > 0) manager.updateAppWidget(ids, views(context));
    }

    /** @return false when the home screen cannot add widgets by itself */
    public static boolean offer(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        return manager != null && manager.isRequestPinAppWidgetSupported()
                && manager.requestPinAppWidget(new ComponentName(context, SosWidget.class), null, null);
    }

    public static RemoteViews views(Context context) {
        SafetyStore store = new SafetyStore(context);
        SafetySession session = store.session();
        boolean sos = store.sosStartedAt() != 0;
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_sos);
        Intent open;
        boolean counting = false;
        if (sos) {
            views.setTextViewText(R.id.widget_title, context.getString(R.string.running_sos));
            open = new Intent(context, SosActivity.class).putExtra(SosActivity.EXTRA_VIEW_ONLY, true);
        } else if (session != null) {
            long now = System.currentTimeMillis();
            boolean missed = session.missedAt != 0;
            boolean paused = session.isPaused(now);
            counting = !missed && !paused && session.endsAt > now;
            views.setTextViewText(R.id.widget_title, context.getString(missed ? R.string.not_confirmed_title
                    : paused ? R.string.widget_paused : Notifications.title(session)));
            views.setChronometer(R.id.widget_time, SystemClock.elapsedRealtime() + session.endsAt - now, null, counting);
            views.setChronometerCountDown(R.id.widget_time, true);
            open = SessionActivity.intent(context, session.type);
        } else {
            views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_hint));
            open = new Intent(context, SplashActivity.class);
        }
        views.setViewVisibility(R.id.widget_time, counting ? View.VISIBLE : View.GONE);
        views.setOnClickPendingIntent(R.id.widget_root, screen(context, 10, open));
        // Opens the same countdown as the button in the app. A running SOS is shown, never sent again.
        views.setOnClickPendingIntent(R.id.widget_sos, screen(context, 11, new Intent(context, SosActivity.class)
                .putExtra(SosActivity.EXTRA_SOURCE, GuardService.SOURCE_WIDGET)));
        return views;
    }

    private static PendingIntent screen(Context context, int code, Intent intent) {
        return PendingIntent.getActivity(context, code, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
