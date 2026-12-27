package tv.tripwire;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Date;
import java.util.List;

public class MainActivity extends Activity implements Store.Listener {
    private static final int BG = 0xFF0B0E14, SURFACE = 0xFF141A24, HAIRLINE = 0xFF232D3C,
        TEXT = 0xFFE6EAF0, MUTED = 0xFF7E8AA0, GREEN = 0xFF34D399, AMBER = 0xFFF4B740, RED = 0xFFF26D6D;

    private float unit;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Store store;
    private TextView clock, totalView, sourcesView, portsView, statusText, toggle, empty;
    private View statusDot;
    private GradientDrawable statusPill;
    private LinearLayout feed;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            clock.setText(DateFormat.format("HH:mm:ss", new Date()));
            ui.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        unit = getResources().getDisplayMetrics().widthPixels / 1920f;
        store = Store.get(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFocusable(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(px(72), px(56), px(72), px(56));
        scroll.addView(root, new ViewGroup.LayoutParams(-1, -2));

        root.addView(header(), wrap());
        View rule = new View(this);
        rule.setBackgroundColor(HAIRLINE);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, Math.max(1, px(2)));
        rl.topMargin = px(26);
        root.addView(rule, rl);

        LinearLayout stats = new LinearLayout(this);
        totalView = stat(stats, "EVENTS");
        sourcesView = stat(stats, "ATTACKERS");
        portsView = stat(stats, "DECOYS LIVE");
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.topMargin = px(32);
        root.addView(stats, sl);

        TextView heading = label(22, MUTED, "LIVE ACTIVITY");
        heading.setLetterSpacing(0.18f);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
        hl.topMargin = px(44);
        hl.bottomMargin = px(16);
        root.addView(heading, hl);

        feed = new LinearLayout(this);
        feed.setOrientation(LinearLayout.VERTICAL);
        root.addView(feed, wrap());
        empty = label(26, MUTED, "No activity. The decoys are listening.");
        empty.setPadding(0, px(26), 0, 0);
        feed.addView(empty);

        TextView foot = label(20, MUTED, "4 decoy services  \u00b7  logging to attacks.jsonl");
        LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(-1, -2);
        fl.topMargin = px(40);
        root.addView(foot, fl);

        setContentView(scroll);
    }

    private View header() {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = label(42, TEXT, "TRIPWIRE");
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setLetterSpacing(0.26f);
        bar.addView(title, wrap());

        LinearLayout pill = new LinearLayout(this);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(px(20), px(10), px(24), px(10));
        statusPill = new GradientDrawable();
        statusPill.setCornerRadius(px(999));
        statusPill.setColor(tint(GREEN, 0x22));
        pill.setBackground(statusPill);
        statusDot = new View(this);
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(GREEN);
        statusDot.setBackground(dot);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(px(18), px(18));
        dl.rightMargin = px(14);
        pill.addView(statusDot, dl);
        statusText = label(24, GREEN, "ARMED");
        statusText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        statusText.setLetterSpacing(0.1f);
        pill.addView(statusText, wrap());
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-2, -2);
        pl.leftMargin = px(28);
        bar.addView(pill, pl);

        bar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        clock = label(34, TEXT, "00:00:00");
        clock.setTypeface(Typeface.MONOSPACE);
        bar.addView(clock, wrap());

        toggle = label(22, MUTED, "OK");
        toggle.setFocusable(true);
        toggle.setFocusableInTouchMode(true);
        toggle.setPadding(px(22), px(14), px(22), px(14));
        GradientDrawable tb = new GradientDrawable();
        tb.setCornerRadius(px(12));
        tb.setStroke(px(2), HAIRLINE);
        toggle.setBackground(tb);
        toggle.setOnFocusChangeListener((v, on) -> {
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(px(12));
            g.setStroke(px(2), on ? TEXT : HAIRLINE);
            toggle.setBackground(g);
        });
        toggle.setOnClickListener(v -> {
            if (SentryService.isRunning()) SentryService.stop(this); else SentryService.start(this);
            ui.postDelayed(this::refreshHeader, 400);
        });
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.leftMargin = px(28);
        bar.addView(toggle, tl);
        return bar;
    }

    @Override
    protected void onStart() {
        super.onStart();
        store.register(this);
        rebuild();
        ui.removeCallbacks(tick);
        tick.run();
        toggle.requestFocus();
    }

    @Override
    protected void onStop() {
        store.unregister(this);
        ui.removeCallbacks(tick);
        super.onStop();
    }

    @Override
    public void onAttack(Attack a) {
        empty.setVisibility(View.GONE);
        feed.addView(row(a), 0);
        while (feed.getChildCount() > 50) feed.removeViewAt(feed.getChildCount() - 1);
        refreshHeader();
    }

    private void rebuild() {
        feed.removeAllViews();
        List<Attack> all = store.snapshot();
        if (all.isEmpty()) {
            feed.addView(empty);
            empty.setVisibility(View.VISIBLE);
        } else {
            for (Attack a : all) feed.addView(row(a));
        }
        refreshHeader();
    }

    private void refreshHeader() {
        boolean on = SentryService.isRunning();
        int c = on ? GREEN : MUTED;
        statusText.setText(on ? "ARMED" : "OFF");
        statusText.setTextColor(c);
        ((GradientDrawable) statusDot.getBackground()).setColor(c);
        statusPill.setColor(tint(c, 0x22));
        toggle.setText(on ? "DISARM" : "ARM");
        totalView.setText(String.valueOf(store.total()));
        sourcesView.setText(String.valueOf(store.uniqueSources()));
        portsView.setText(on ? "4" : "0");
    }

    private View row(Attack a) {
        int sev = a.severity >= 3 ? RED : a.severity == 2 ? AMBER : MUTED;
        String tag = a.severity >= 3 ? "HIGH" : a.severity == 2 ? "MED" : "LOW";

        LinearLayout card = new LinearLayout(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(px(28), px(22), px(28), px(22));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(SURFACE);
        bg.setCornerRadius(px(14));
        card.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = px(12);
        card.setLayoutParams(lp);

        TextView sevChip = label(20, sev, tag);
        sevChip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        sevChip.setLetterSpacing(0.08f);
        sevChip.setGravity(Gravity.CENTER);
        sevChip.setPadding(px(16), px(8), px(16), px(8));
        GradientDrawable chip = new GradientDrawable();
        chip.setCornerRadius(px(8));
        chip.setColor(tint(sev, 0x26));
        sevChip.setBackground(chip);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(px(96), -2);
        cl.rightMargin = px(26);
        card.addView(sevChip, cl);

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        TextView svc = label(30, TEXT, a.service);
        svc.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        TextView src = label(26, MUTED, "  \u2190  " + a.source);
        src.setTypeface(Typeface.MONOSPACE);
        line.addView(svc, wrap());
        line.addView(src, wrap());
        TextView detail = label(25, MUTED, a.detail);
        detail.setSingleLine(true);
        detail.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, -2);
        dl.topMargin = px(6);
        mid.addView(line, wrap());
        mid.addView(detail, dl);
        card.addView(mid, new LinearLayout.LayoutParams(0, -2, 1f));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.END);
        TextView tech = label(23, sev, a.technique);
        tech.setTypeface(Typeface.MONOSPACE);
        tech.setGravity(Gravity.CENTER);
        tech.setPadding(px(16), px(7), px(16), px(7));
        GradientDrawable tc = new GradientDrawable();
        tc.setCornerRadius(px(8));
        tc.setStroke(px(2), tint(sev, 0x66));
        tech.setBackground(tc);
        right.addView(tech, wrapEnd());
        TextView tactic = label(21, MUTED, a.tactic);
        tactic.setGravity(Gravity.END);
        LinearLayout.LayoutParams tal = new LinearLayout.LayoutParams(-2, -2);
        tal.topMargin = px(8);
        tal.gravity = Gravity.END;
        right.addView(tactic, tal);
        TextView when = label(20, MUTED, DateFormat.format("HH:mm:ss", new Date(a.time)).toString());
        when.setTypeface(Typeface.MONOSPACE);
        when.setGravity(Gravity.END);
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(-2, -2);
        wl.topMargin = px(4);
        wl.gravity = Gravity.END;
        right.addView(when, wl);
        card.addView(right, wrap());
        return card;
    }

    private TextView stat(LinearLayout parent, String caption) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(34), px(26), px(34), px(28));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(SURFACE);
        bg.setCornerRadius(px(16));
        box.setBackground(bg);
        TextView number = label(62, TEXT, "0");
        number.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        TextView cap = label(22, MUTED, caption);
        cap.setLetterSpacing(0.14f);
        LinearLayout.LayoutParams capl = new LinearLayout.LayoutParams(-2, -2);
        capl.topMargin = px(6);
        box.addView(number, wrap());
        box.addView(cap, capl);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        if (parent.getChildCount() > 0) lp.leftMargin = px(24);
        parent.addView(box, lp);
        return number;
    }

    private int tint(int color, int alpha) {
        return color & 0x00FFFFFF | alpha << 24;
    }

    private LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(-2, -2);
    }

    private LinearLayout.LayoutParams wrapEnd() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.gravity = Gravity.END;
        return lp;
    }

    private TextView label(float size, int color, String s) {
        TextView v = new TextView(this);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * unit);
        v.setTextColor(color);
        v.setText(s);
        return v;
    }

    private int px(float v) {
        return Math.round(v * unit);
    }
}
