package com.nsof.tvhistory;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.media.tv.TvView;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** The inputs of the TV set — tuner and HDMI — as a list; picking one shows it. */
public class TvInputsActivity extends Activity {

    private Prefs prefs;
    private FrameLayout screen;
    private TvView live;
    private final List<TvInputInfo> inputs = new ArrayList<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        T.init(prefs);

        screen = new FrameLayout(this);
        screen.setBackgroundColor(0xFF0E0E10);
        setContentView(screen);

        TvInputManager manager = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        if (manager != null) inputs.addAll(manager.getTvInputList());
        String wanted = getIntent() == null ? null : getIntent().getStringExtra("inputId");
        // Tuner first, then HDMI in numeric order, then the rest — the same order as the set's own
        // source list, and the one viewers expect.
        java.util.Collections.sort(inputs, new java.util.Comparator<TvInputInfo>() {
            @Override public int compare(TvInputInfo a, TvInputInfo b) {
                int ra = rank(a);
                int rb = rank(b);
                if (ra != rb) return ra - rb;
                return labelOf(a).compareToIgnoreCase(labelOf(b));
            }
        });
        buildList();
        if (wanted != null) {
            for (TvInputInfo info : inputs) {
                if (info.getId().equals(wanted)) {
                    watch(info);
                    break;
                }
            }
        }
    }

    private void buildList() {
        if (live != null) {
            screen.removeAllViews();
            live = null;
        }

        ScrollView scroller = new ScrollView(this);
        scroller.setClipChildren(false);
        scroller.setClipToPadding(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(48), dp(24), dp(48), dp(36));
        root.setClipChildren(false);

        TextView title = new TextView(this);
        title.setText(T.of("ТВ и входы"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        title.setTextColor(0xFFF2F2F5);
        title.setPadding(0, 0, 0, dp(18));
        root.addView(title);

        View first = null;
        for (final TvInputInfo input : inputs) {
            View tile = inputTile(input);
            root.addView(tile);
            if (first == null) first = tile;
        }
        if (inputs.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(T.of("Входов не найдено"));
            none.setTextColor(0xFF9C9CA6);
            root.addView(none);
        }

        scroller.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        screen.addView(scroller, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        Ui.rtl(screen);
        if (first != null) first.requestFocus();
    }

    private View inputTile(final TvInputInfo input) {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setFocusable(true);
        line.setClickable(true);
        line.setPadding(dp(20), dp(14), dp(20), dp(14));
        line.setBackground(face(false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        line.setLayoutParams(lp);

        ImageView icon = new ImageView(this);
        android.graphics.drawable.Drawable d = input.loadIcon(this);
        if (d != null) icon.setImageDrawable(d);
        line.addView(icon, new LinearLayout.LayoutParams(dp(28), dp(28)));

        TextView name = new TextView(this);
        CharSequence label = input.loadLabel(this);
        name.setText(label == null ? input.getId() : label.toString());
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        name.setTextColor(0xFFE6E1E6);
        name.setPadding(dp(16), 0, 0, 0);
        line.addView(name);

        line.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) { v.setBackground(face(focused)); }
        });
        line.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { watch(input); }
        });
        return line;
    }

    /** Hands the screen to the input; Back brings the list back. */
    private void watch(TvInputInfo input) {
        live = new TvView(this);
        live.setCallback(new TvView.TvInputCallback() {
            @Override public void onConnectionFailed(String inputId) {
                buildList();
            }
        });
        screen.removeAllViews();
        screen.addView(live, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        try {
            live.tune(input.getId(), android.net.Uri.EMPTY);
        } catch (Throwable e) {
            buildList();
        }
    }

    private int rank(TvInputInfo input) {
        int type = input.getType();
        if (type == TvInputInfo.TYPE_TUNER) return 0;
        if (type == TvInputInfo.TYPE_HDMI) return 1;
        if (type == TvInputInfo.TYPE_COMPOSITE || type == TvInputInfo.TYPE_SVIDEO) return 2;
        if (type == TvInputInfo.TYPE_SCART) return 3;
        return 4;
    }

    private String labelOf(TvInputInfo input) {
        CharSequence label = input.loadLabel(this);
        return label == null ? input.getId() : label.toString();
    }

    private GradientDrawable face(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(12));
        d.setColor(focused ? 0x1AFFFFFF : 0x00000000);
        d.setStroke(dp(focused ? 2 : 1), focused ? Ui.accent(prefs) : 0x333F3E46);
        return d;
    }

    @Override public void onBackPressed() {
        if (live != null) {
            live.reset();
            buildList();
            return;
        }
        super.onBackPressed();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
