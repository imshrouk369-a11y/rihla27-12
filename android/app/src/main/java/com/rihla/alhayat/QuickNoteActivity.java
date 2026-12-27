package com.rihla.alhayat;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * بطاقة كتابة سريعة تظهر فوق الشاشة الرئيسية عند الضغط على ويدجت «يومياتي».
 * الكتابة بلوحة المفاتيح، أو بخط اليد (إصبع أو قلم) وتُحفظ كصورة.
 * الملاحظة تذهب إلى DiaryInbox، ثم ينقلها التطبيق إلى يومياتك عند فتحه.
 */
public class QuickNoteActivity extends Activity {
    public static final String EXTRA_MODE = "mode";
    public static final String MODE_TEXT = "text";
    public static final String MODE_HAND = "hand";
    private static final String[] MOODS = {"😞", "😕", "😐", "🙂", "😄"};

    private boolean night, en, hand;
    private int cBg, cCard, cInk, cMuted, cPri, cPri2, cLine, cOnPri;
    private EditText text;
    private DrawView draw;
    private LinearLayout handTools;
    private TextView tabText, tabHand, hint;
    private final TextView[] moodViews = new TextView[5];
    private int mood = -1;

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private String L(String key, String ar, String enTxt) {
        return DiaryInbox.t(this, key, ar, enTxt);
    }

    private GradientDrawable round(int color, float radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) g.setStroke(dp(1), strokeColor);
        return g;
    }

    private TextView label(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView pill(String s, boolean primary) {
        TextView t = label(s, 15, primary ? cOnPri : cPri, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(12), dp(14), dp(12));
        t.setBackground(round(primary ? cPri : cPri2, 99, 0));
        return t;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        en = DiaryInbox.isEnglish(this);
        hand = MODE_HAND.equals(getIntent().getStringExtra(EXTRA_MODE));
        cBg = night ? 0xFF0E1913 : 0xFFFBF7EF;
        cCard = night ? 0xFF15231B : 0xFFFFFFFF;
        cInk = night ? 0xFFE4EEE6 : 0xFF1F2A22;
        cMuted = night ? 0xFF93A799 : 0xFF6B7368;
        cPri = night ? 0xFF5DB27D : 0xFF2E6B45;
        cPri2 = night ? 0xFF1C3727 : 0xFFE7F0E2;
        cLine = night ? 0xFF243A2D : 0xFFECE5D6;
        cOnPri = night ? 0xFF08150D : 0xFFFFFFFF;

        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | (hand ? WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN : WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE));

        // خلفية معتمة؛ الضغط خارج البطاقة يغلقها إن كانت فارغة
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0x99000000);
        root.setOnClickListener(v -> { if (isEmpty()) finish(); });

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setLayoutDirection(en ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        card.setPadding(dp(18), dp(16), dp(18), dp(18));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(cBg);
        float r = dp(26);
        cardBg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        card.setBackground(cardBg);
        card.setClickable(true); // لا يمرر الضغط للخلفية
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        root.addView(card, cardLp);

        // العنوان والتاريخ
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label("📔  " + L("wdTitle", "يومياتي", "My diary"), 18, cInk, true);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        String date = new SimpleDateFormat("EEEE d MMMM", en ? Locale.ENGLISH : new Locale("ar", "EG")).format(new Date());
        head.addView(label(TasksWidgetProvider.toLatinDigits(date), 12, cMuted, false));
        card.addView(head);

        // تبويبا الكتابة
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(dp(4), dp(4), dp(4), dp(4));
        tabs.setBackground(round(night ? 0xFF132219 : 0xFFF1ECE0, 16, 0));
        tabText = label(L("wdKeyboard", "⌨️ كتابة", "⌨️ Type"), 14, cMuted, true);
        tabHand = label(L("wdHandTab", "✍️ بخط اليد", "✍️ Handwriting"), 14, cMuted, true);
        for (TextView tv : new TextView[]{tabText, tabHand}) {
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(dp(8), dp(9), dp(8), dp(9));
            tabs.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        tabText.setOnClickListener(v -> setMode(false));
        tabHand.setOnClickListener(v -> setMode(true));
        LinearLayout.LayoutParams tabsLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tabsLp.topMargin = dp(12);
        card.addView(tabs, tabsLp);

        // مساحة الكتابة
        FrameLayout area = new FrameLayout(this);
        LinearLayout.LayoutParams areaLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(230));
        areaLp.topMargin = dp(10);
        card.addView(area, areaLp);

        text = new EditText(this);
        text.setHint(L("wdPh", "اكتب بحرية: ما الذي حدث اليوم؟ وما الذي تعلمته؟", "Write freely: what happened today, and what did you learn?"));
        text.setHintTextColor(cMuted);
        text.setTextColor(cInk);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        text.setGravity(Gravity.TOP | Gravity.START);
        text.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        text.setSingleLine(false);
        text.setPadding(dp(14), dp(12), dp(14), dp(12));
        text.setBackground(round(cCard, 16, cLine));
        area.addView(text, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        draw = new DrawView(this, night ? 0xFF112019 : 0xFFFFFFFF, cInk);
        draw.setBackground(round(night ? 0xFF112019 : 0xFFFFFFFF, 16, cLine));
        area.addView(draw, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        hint = label("", 12, cMuted, false);
        hint.setPadding(0, dp(6), 0, 0);
        card.addView(hint);

        // أدوات الرسم
        handTools = new LinearLayout(this);
        handTools.setOrientation(LinearLayout.HORIZONTAL);
        TextView undo = label("↶  " + L("wdUndo", "تراجع", "Undo"), 14, cPri, true);
        TextView clear = label("🗑  " + L("wdClear", "مسح", "Clear"), 14, cPri, true);
        for (TextView tv : new TextView[]{undo, clear}) {
            tv.setPadding(dp(12), dp(8), dp(12), dp(8));
            tv.setBackground(round(cPri2, 99, 0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(8));
            handTools.addView(tv, lp);
        }
        undo.setOnClickListener(v -> draw.undo());
        clear.setOnClickListener(v -> draw.clear());
        LinearLayout.LayoutParams toolsLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        toolsLp.topMargin = dp(6);
        card.addView(handTools, toolsLp);

        // المزاج
        LinearLayout moods = new LinearLayout(this);
        moods.setOrientation(LinearLayout.HORIZONTAL);
        moods.setGravity(Gravity.CENTER_VERTICAL);
        moods.addView(label(L("wdMood", "المزاج", "Mood") + "  ", 13, cMuted, true));
        for (int i = 0; i < 5; i++) {
            final int k = i;
            TextView m = label(MOODS[i], 22, cInk, false);
            m.setGravity(Gravity.CENTER);
            m.setPadding(dp(6), dp(2), dp(6), dp(2));
            m.setOnClickListener(v -> { mood = (mood == k) ? -1 : k; paintMoods(); });
            moodViews[i] = m;
            moods.addView(m);
        }
        LinearLayout.LayoutParams moodsLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        moodsLp.topMargin = dp(10);
        card.addView(moods, moodsLp);
        paintMoods();

        // الأزرار
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        TextView cancel = label(L("wdCancel", "إلغاء", "Cancel"), 15, cMuted, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(dp(18), dp(12), dp(18), dp(12));
        cancel.setOnClickListener(v -> finish());
        TextView save = pill("✓  " + L("wdSave", "حفظ في يومياتي", "Save to diary"), true);
        save.setOnClickListener(v -> save());
        actions.addView(cancel);
        actions.addView(save, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actLp.topMargin = dp(14);
        card.addView(actions, actLp);

        setContentView(root);
        setMode(hand);
    }

    private void paintMoods() {
        for (int i = 0; i < 5; i++) {
            moodViews[i].setBackground(i == mood ? round(cPri2, 99, cPri) : null);
            moodViews[i].setAlpha(mood == -1 || i == mood ? 1f : 0.45f);
        }
    }

    private void setMode(boolean h) {
        hand = h;
        text.setVisibility(h ? View.GONE : View.VISIBLE);
        draw.setVisibility(h ? View.VISIBLE : View.GONE);
        handTools.setVisibility(h ? View.VISIBLE : View.GONE);
        tabText.setBackground(h ? null : round(cCard, 12, 0));
        tabHand.setBackground(h ? round(cCard, 12, 0) : null);
        tabText.setTextColor(h ? cMuted : cPri);
        tabHand.setTextColor(h ? cPri : cMuted);
        hint.setText(h
                ? L("wdHandHint", "اكتب أو ارسم بإصبعك أو بالقلم؛ تُحفظ كصورة في يومياتك.", "Write or draw with your finger or a stylus; it's saved as an image in your diary.")
                : L("wdTextHint", "مع قلم ذكي على الأجهزة الداعمة: اكتب بخطك داخل الخانة ويتحول إلى نص.", "With a stylus on supported devices, handwrite inside the box and it becomes text."));
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (h) {
            if (imm != null) imm.hideSoftInputFromWindow(text.getWindowToken(), 0);
        } else {
            text.requestFocus();
            text.postDelayed(() -> { if (imm != null) imm.showSoftInput(text, InputMethodManager.SHOW_IMPLICIT); }, 150);
        }
    }

    private boolean isEmpty() {
        return text.getText().toString().trim().isEmpty() && draw.isEmpty();
    }

    private void save() {
        String s = text.getText().toString().trim();
        if (s.isEmpty() && draw.isEmpty()) {
            Toast.makeText(this, L("wdEmpty", "اكتب أو ارسم شيئًا أولًا", "Write or draw something first"), Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            long now = System.currentTimeMillis();
            JSONObject e = new JSONObject();
            e.put("id", now);
            e.put("d", now);
            e.put("text", s);
            if (mood >= 0) e.put("mood", mood);
            if (!draw.isEmpty()) e.put("img", draw.toDataUrl());
            e.put("src", "widget");
            DiaryInbox.add(this, e);
            DiaryInbox.refreshWidgets(this);
            Toast.makeText(this, L("wdSaved", "حُفظت في يومياتك ✍️", "Saved to your diary ✍️"), Toast.LENGTH_SHORT).show();
        } catch (Exception ex) {
            Toast.makeText(this, "Error", Toast.LENGTH_SHORT).show();
        }
        finish();
    }

    /** لوحة رسم بسيطة تدعم الإصبع والقلم (مع ضغط القلم) */
    static class DrawView extends View {
        private static class Stroke { final Path path = new Path(); float width; }
        private final List<Stroke> strokes = new ArrayList<>();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int bg, ink;
        private Stroke cur;
        private float lx, ly;

        DrawView(Context ctx, int bg, int ink) {
            super(ctx);
            this.bg = bg;
            this.ink = ink;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        boolean isEmpty() { return strokes.isEmpty(); }
        void undo() { if (!strokes.isEmpty()) { strokes.remove(strokes.size() - 1); invalidate(); } }
        void clear() { strokes.clear(); invalidate(); }

        private float base() { return getResources().getDisplayMetrics().density * 3f; }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            float x = e.getX(), y = e.getY();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    cur = new Stroke();
                    boolean stylus = e.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS;
                    cur.width = stylus ? base() * (0.5f + Math.min(1f, e.getPressure())) : base();
                    cur.path.moveTo(x, y);
                    cur.path.lineTo(x + 0.1f, y + 0.1f);
                    strokes.add(cur);
                    lx = x; ly = y;
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (cur == null) return true;
                    for (int h = 0; h < e.getHistorySize(); h++) {
                        float hx = e.getHistoricalX(h), hy = e.getHistoricalY(h);
                        cur.path.quadTo(lx, ly, (hx + lx) / 2, (hy + ly) / 2);
                        lx = hx; ly = hy;
                    }
                    cur.path.quadTo(lx, ly, (x + lx) / 2, (y + ly) / 2);
                    lx = x; ly = y;
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (cur != null) cur.path.lineTo(x, y);
                    cur = null;
                    invalidate();
                    return true;
                default:
                    return true;
            }
        }

        private void paintStrokes(Canvas c, int color) {
            paint.setColor(color);
            for (Stroke s : strokes) {
                paint.setStrokeWidth(s.width);
                c.drawPath(s.path, paint);
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            paintStrokes(c, ink);
        }

        /** صورة JPEG بخلفية بيضاء وحبر داكن، مصغّرة لعرض 900 بكسل كحد أقصى */
        String toDataUrl() {
            int w = Math.max(1, getWidth()), h = Math.max(1, getHeight());
            Bitmap full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(full);
            c.drawColor(Color.WHITE);
            paintStrokes(c, 0xFF1F2A22);
            Bitmap out = full;
            if (w > 900) {
                out = Bitmap.createScaledBitmap(full, 900, Math.max(1, Math.round(h * 900f / w)), true);
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            out.compress(Bitmap.CompressFormat.JPEG, 80, bos);
            return "data:image/jpeg;base64," + Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);
        }
    }
}
