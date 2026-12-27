package tv.tripwire;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
    private static final int NIGHT = 0xFF0B0E14, CARD = 0xFF161C28, GREEN = 0xFF34D399, RED = 0xFFF87171,
        AMBER = 0xFFFBBF24, MIST = 0xFF8A93A6, WHITE = 0xFFFFFFFF;

    private float unit;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Store store;
    private TextView state, addr, totalView, sourcesView, portsView, hint, empty;
    private LinearLayout feed;
    private View dot;

    private final Runnable clock = new Runnable() {
        @Override public void run() {
            refreshHeader();
            ui.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        unit = getResources().getDisplayMetrics().widthPixels / 1920f;
        store = Store.get(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(NIGHT);
        scroll.setFocusable(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(px(96), px(64), px(96), px(64));
        scroll.addView(root, new ViewGroup.LayoutParams(-1, -2));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        dot = new View(this);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(MIST);
        dot.setBackground(circle);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(px(26), px(26));
        dp.rightMargin = px(22);
        head.addView(dot, dp);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView name = text(54, WHITE, "sans-serif-medium");
        name.setText("Tripwire");
        state = text(28, MIST, "sans-serif");
        titles.addView(name);
        titles.addView(state);
        head.addView(titles, new LinearLayout.LayoutParams(0, -2, 1f));
        addr = text(28, MIST, "monospace");
        addr.setGravity(Gravity.END);
        head.addView(addr, new LinearLayout.LayoutParams(-2, -2));
        root.addView(head, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout stats = new LinearLayout(this);
        LinearLayout.LayoutParams statsLp = new LinearLayout.LayoutParams(-1, -2);
        statsLp.topMargin = px(40);
        totalView = stat(stats, "Events");
        sourcesView = stat(stats, "Attackers");
        portsView = stat(stats, "Traps up");
        root.addView(stats, statsLp);

        hint = text(30, WHITE, "sans-serif-medium");
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(px(40), px(28), px(40), px(28));
        hint.setFocusable(true);
        hint.setFocusableInTouchMode(true);
        GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(px(20));
        pill.setColor(CARD);
        hint.setBackground(pill);
        GradientDrawable ring = new GradientDrawable();
        ring.setCornerRadius(px(20));
        ring.setColor(CARD);
        ring.setStroke(px(3), WHITE);
        hint.setOnFocusChangeListener((v, on) -> hint.setBackground(on ? ring : pill));
        hint.setOnClickListener(v -> toggle());
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-2, -2);
        hp.topMargin = px(40);
        root.addView(hint, hp);

        TextView heading = text(26, MIST, "sans-serif-medium");
        heading.setText("LIVE ACTIVITY");
        heading.setLetterSpacing(0.15f);
        LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(-1, -2);
        fl.topMargin = px(56);
        fl.bottomMargin = px(20);
        root.addView(heading, fl);

        feed = new LinearLayout(this);
        feed.setOrientation(LinearLayout.VERTICAL);
        root.addView(feed, new LinearLayout.LayoutParams(-1, -2));
        empty = text(30, MIST, "sans-serif");
        empty.setText("Nothing yet. The decoys are waiting.");
        empty.setPadding(0, px(30), 0, 0);
        feed.addView(empty);

        setContentView(scroll);
    }

    @Override
    protected void onStart() {
        super.onStart();
        store.register(this);
        rebuild();
        ui.removeCallbacks(clock);
        clock.run();
        hint.requestFocus();
    }

    @Override
    protected void onStop() {
        store.unregister(this);
        ui.removeCallbacks(clock);
        super.onStop();
    }

    @Override
    public void onAttack(Attack a) {
        empty.setVisibility(View.GONE);
        feed.addView(row(a), 0);
        while (feed.getChildCount() > 60) feed.removeViewAt(feed.getChildCount() - 1);
        refreshHeader();
    }

    private void toggle() {
        if (SentryService.isRunning()) SentryService.stop(this); else SentryService.start(this);
        ui.postDelayed(this::refreshHeader, 400);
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
        state.setText(on ? "Armed \u00b7 decoys listening" : "Off \u00b7 not listening");
        state.setTextColor(on ? GREEN : MIST);
        ((GradientDrawable) dot.getBackground()).setColor(on ? GREEN : MIST);
        hint.setText(on ? "Disarm" : "Arm the traps");
        addr.setText(ipLine());
        totalView.setText(String.valueOf(store.total()));
        sourcesView.setText(String.valueOf(store.uniqueSources()));
        portsView.setText(on ? "4" : "0");
    }

    private String ipLine() {
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            int ip = wm.getConnectionInfo().getIpAddress();
            if (ip != 0) return String.format(java.util.Locale.ROOT, "%d.%d.%d.%d",
                ip & 0xff, ip >> 8 & 0xff, ip >> 16 & 0xff, ip >> 24 & 0xff);
        } catch (RuntimeException ignored) {}
        return "this box";
    }

    private View row(Attack a) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(px(30), px(24), px(30), px(24));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(px(18));
        card.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = px(14);
        card.setLayoutParams(lp);

        View bar = new View(this);
        int colour = a.severity >= 3 ? RED : a.severity == 2 ? AMBER : MIST;
        GradientDrawable barbg = new GradientDrawable();
        barbg.setColor(colour);
        barbg.setCornerRadius(px(4));
        bar.setBackground(barbg);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(px(8), px(64));
        bp.rightMargin = px(26);
        card.addView(bar, bp);

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        TextView top = text(32, WHITE, "sans-serif-medium");
        top.setText(a.service + "  \u2190  " + a.source);
        TextView detail = text(27, MIST, "sans-serif");
        detail.setText(a.detail);
        detail.setSingleLine(true);
        detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
        mid.addView(top);
        mid.addView(detail);
        card.addView(mid, new LinearLayout.LayoutParams(0, -2, 1f));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.END);
        TextView att = text(27, colour, "monospace");
        att.setText(a.technique);
        att.setGravity(Gravity.END);
        TextView tactic = text(23, MIST, "sans-serif");
        tactic.setText(a.tactic);
        tactic.setGravity(Gravity.END);
        TextView when = text(23, MIST, "monospace");
        when.setText(DateFormat.format("HH:mm:ss", new Date(a.time)));
        when.setGravity(Gravity.END);
        right.addView(att);
        right.addView(tactic);
        right.addView(when);
        card.addView(right, new LinearLayout.LayoutParams(-2, -2));
        return card;
    }

    private TextView stat(LinearLayout parent, String label) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(34), px(28), px(34), px(28));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(px(20));
        box.setBackground(bg);
        TextView number = text(60, WHITE, "sans-serif-light");
        number.setText("0");
        TextView cap = text(24, MIST, "sans-serif");
        cap.setText(label);
        box.addView(number);
        box.addView(cap);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        if (parent.getChildCount() > 0) lp.leftMargin = px(28);
        parent.addView(box, lp);
        return number;
    }

    private TextView text(float size, int colour, String family) {
        TextView v = new TextView(this);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * unit);
        v.setTextColor(colour);
        v.setTypeface(Typeface.create(family, Typeface.NORMAL));
        return v;
    }

    private int px(float v) { return Math.round(v * unit); }
}
