package com.rihla.alhayat;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.HashSet;
import java.util.Set;

/**
 * صندوق وارد اليوميات: الملاحظات المكتوبة من ويدجت «يومياتي» تُحفظ هنا،
 * ثم ينقلها التطبيق إلى يومياتك عند فتحه ويؤكد استلامها (ack) فتُحذف من الصندوق.
 */
public final class DiaryInbox {
    private static final String PREFS = "rihla_diary";
    private static final String KEY_INBOX = "inbox";
    private static final String KEY_LABELS = "labels";

    private DiaryInbox() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized String getJson(Context ctx) {
        return prefs(ctx).getString(KEY_INBOX, "[]");
    }

    public static synchronized int count(Context ctx) {
        try { return new JSONArray(getJson(ctx)).length(); } catch (Exception e) { return 0; }
    }

    public static synchronized void add(Context ctx, JSONObject entry) {
        try {
            JSONArray arr = new JSONArray(getJson(ctx));
            arr.put(entry);
            prefs(ctx).edit().putString(KEY_INBOX, arr.toString()).commit();
        } catch (Exception ignored) {}
    }

    /** يحذف فقط الملاحظات التي أكد التطبيق حفظها، فلا تضيع ملاحظة كُتبت أثناء المزامنة */
    public static synchronized void ack(Context ctx, String idsCsv) {
        if (idsCsv == null || idsCsv.isEmpty()) return;
        Set<String> ids = new HashSet<>();
        for (String s : idsCsv.split(",")) if (!s.trim().isEmpty()) ids.add(s.trim());
        try {
            JSONArray arr = new JSONArray(getJson(ctx)), keep = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                if (!ids.contains(String.valueOf(o.optLong("id")))) keep.put(o);
            }
            prefs(ctx).edit().putString(KEY_INBOX, keep.toString()).commit();
        } catch (Exception ignored) {}
    }

    /** اللغة ونصوص الواجهة يرسلها التطبيق (عربي/إنجليزي) */
    public static void setLabels(Context ctx, String json) {
        prefs(ctx).edit().putString(KEY_LABELS, json == null ? "" : json).apply();
    }

    public static JSONObject labels(Context ctx) {
        try { return new JSONObject(prefs(ctx).getString(KEY_LABELS, "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    public static boolean isEnglish(Context ctx) {
        return "en".equals(labels(ctx).optString("lang", "ar"));
    }

    /** نص مترجم مع قيمة عربية احتياطية حتى قبل أول فتح للتطبيق */
    public static String t(Context ctx, String key, String arFallback, String enFallback) {
        JSONObject l = labels(ctx);
        JSONObject m = l.optJSONObject("labels");
        if (m != null && m.has(key)) return m.optString(key);
        return "en".equals(l.optString("lang", "ar")) ? enFallback : arFallback;
    }

    public static void refreshWidgets(Context ctx) {
        AppWidgetManager m = AppWidgetManager.getInstance(ctx);
        int[] ids = m.getAppWidgetIds(new ComponentName(ctx, DiaryWidgetProvider.class));
        if (ids == null) return;
        for (int id : ids) DiaryWidgetProvider.updateWidget(ctx, m, id);
    }
}
