package com.rihla.alhayat;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;

/** ويدجت «يومياتي»: زر للكتابة بلوحة المفاتيح وزر للكتابة بخط اليد */
public class DiaryWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context ctx, AppWidgetManager m, int[] ids) {
        for (int id : ids) updateWidget(ctx, m, id);
    }

    static PendingIntent noteIntent(Context ctx, String mode, int requestCode) {
        Intent i = new Intent(ctx, QuickNoteActivity.class);
        i.putExtra(QuickNoteActivity.EXTRA_MODE, mode);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return PendingIntent.getActivity(ctx, requestCode, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void updateWidget(Context ctx, AppWidgetManager m, int widgetId) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_diary);
        v.setTextViewText(R.id.d_title, DiaryInbox.t(ctx, "wdTitle", "يومياتي", "My diary"));
        v.setTextViewText(R.id.d_write, DiaryInbox.t(ctx, "wdWrite", "⌨️  اكتب", "⌨️  Type"));
        v.setTextViewText(R.id.d_hand, DiaryInbox.t(ctx, "wdHand", "✍️  بخط اليد", "✍️  Handwrite"));

        int pending = DiaryInbox.count(ctx);
        if (pending > 0) {
            String s = DiaryInbox.t(ctx, "wdPending", "{n} بانتظار فتح التطبيق", "{n} waiting for the app")
                    .replace("{n}", String.valueOf(pending));
            v.setTextViewText(R.id.d_sub, s);
        } else {
            v.setTextViewText(R.id.d_sub, DiaryInbox.t(ctx, "wdSub", "سطر واحد يكفي", "One line is enough"));
        }
        v.setViewVisibility(R.id.d_sub, View.VISIBLE);

        v.setOnClickPendingIntent(R.id.d_write, noteIntent(ctx, QuickNoteActivity.MODE_TEXT, 20));
        v.setOnClickPendingIntent(R.id.d_hand, noteIntent(ctx, QuickNoteActivity.MODE_HAND, 21));
        v.setOnClickPendingIntent(R.id.d_header, noteIntent(ctx, QuickNoteActivity.MODE_TEXT, 22));
        m.updateAppWidget(widgetId, v);
    }
}
