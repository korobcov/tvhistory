package com.nsof.tvhistory;

import android.content.Context;
import android.graphics.Typeface;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Launcher top bar: clock, full-width date/weather lines, and Search / TV / System / Lura pill buttons. */
final class HeaderBar {

    interface Actions {
        void onSearch();
        void onTvInputs();
        void onSystemSettings();
        void onSettings();
        void onButtonFocused();
        void onHeightChanged();
    }

    private final Context ctx;
    private final Prefs prefs;
    private final Actions actions;

    final LinearLayout root;
    private final TextView clockView;
    private final TextView dateView;
    private final TextView weatherView;
    private final TextView weatherSubView;
    final TextView searchView;
    final TextView tvInputsView;
    final TextView systemSettingsView;
    final TextView gearView;
    private boolean weatherAsked;

    HeaderBar(Context ctx, Prefs prefs, Actions actions) {
        this.ctx = ctx;
        this.prefs = prefs;
        this.actions = actions;

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Ui.dp(ctx, 48), Ui.dp(ctx, 24), Ui.dp(ctx, 48), Ui.dp(ctx, 6));

        LinearLayout topRow = new LinearLayout(ctx);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.TOP);

        clockView = new TextView(ctx);
        clockView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 52);
        clockView.setTextColor(0xFFFFFFFF);
        clockView.setIncludeFontPadding(false);
        clockView.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        clockView.setShadowLayer(Ui.dp(ctx, 6), 0, Ui.dp(ctx, 2), 0xAA000000);
        topRow.addView(clockView, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout buttons = new LinearLayout(ctx);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.TOP);
        searchView = pill("🔍", T.of("Поиск"), new Runnable() {
            @Override public void run() { HeaderBar.this.actions.onSearch(); }
        }, false);
        buttons.addView(searchView);
        tvInputsView = pill("▣", T.of("ТВ и входы"), new Runnable() {
            @Override public void run() { HeaderBar.this.actions.onTvInputs(); }
        }, true);
        buttons.addView(tvInputsView);
        systemSettingsView = pill("⚙", T.of("Настройки ТВ"), new Runnable() {
            @Override public void run() { HeaderBar.this.actions.onSystemSettings(); }
        }, true);
        buttons.addView(systemSettingsView);
        gearView = pill("◆", "Lura", new Runnable() {
            @Override public void run() { HeaderBar.this.actions.onSettings(); }
        }, true);
        buttons.addView(gearView);
        topRow.addView(buttons);
        root.addView(topRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout line = new LinearLayout(ctx);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(0, Ui.dp(ctx, 6), 0, 0);
        dateView = new TextView(ctx);
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        dateView.setTextColor(0xFFF1F5F9);
        dateView.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        dateView.setShadowLayer(Ui.dp(ctx, 4), 0, Ui.dp(ctx, 1), 0xD9000000);
        line.addView(dateView);

        weatherView = new TextView(ctx);
        weatherView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        weatherView.setTextColor(0xFFF1F5F9);
        weatherView.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        weatherView.setShadowLayer(Ui.dp(ctx, 4), 0, Ui.dp(ctx, 1), 0xD9000000);
        weatherView.setSingleLine(true);
        weatherView.setEllipsize(TextUtils.TruncateAt.END);
        weatherView.setPadding(Ui.dp(ctx, 12), 0, Ui.dp(ctx, 16), 0);
        line.addView(weatherView);
        root.addView(line, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        weatherSubView = new TextView(ctx);
        weatherSubView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        weatherSubView.setTextColor(0xFFE2E8F0);
        weatherSubView.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        weatherSubView.setShadowLayer(Ui.dp(ctx, 4), 0, Ui.dp(ctx, 1), 0xD9000000);
        weatherSubView.setSingleLine(true);
        weatherSubView.setEllipsize(TextUtils.TruncateAt.END);
        weatherSubView.setPadding(0, Ui.dp(ctx, 2), 0, 0);
        weatherSubView.setVisibility(View.GONE);
        root.addView(weatherSubView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        updatePrefs();
        updateClock();
        showWeather();
    }

    boolean isButton(View v) {
        return v == searchView || v == tvInputsView || v == systemSettingsView || v == gearView;
    }

    void updatePrefs() {
        boolean showSearch = prefs.showSearch();
        searchView.setText("🔍  " + T.of("Поиск"));
        searchView.setVisibility(showSearch ? View.VISIBLE : View.GONE);

        String mode = prefs.tvInputsMode();
        boolean showTv = Prefs.TV_INPUTS_SHOW.equals(mode)
                || (!Prefs.TV_INPUTS_HIDE.equals(mode) && hasTuner());
        tvInputsView.setText("▣  " + T.of("ТВ и входы"));
        tvInputsView.setVisibility(showTv ? View.VISIBLE : View.GONE);
        if (tvInputsView.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) tvInputsView.getLayoutParams();
            lp.leftMargin = showSearch ? Ui.dp(ctx, 10) : 0;
            tvInputsView.setLayoutParams(lp);
        }

        systemSettingsView.setText("⚙  " + T.of("Настройки ТВ"));
        if (systemSettingsView.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) systemSettingsView.getLayoutParams();
            lp.leftMargin = (showSearch || showTv) ? Ui.dp(ctx, 10) : 0;
            systemSettingsView.setLayoutParams(lp);
        }
    }

    void updateClock() {
        long now = System.currentTimeMillis();
        Locale loc = Locale.forLanguageTag(T.code());
        clockView.setText(new SimpleDateFormat("HH:mm", loc).format(new Date(now)));
        String date = new SimpleDateFormat("EEEE, d MMMM", loc).format(new Date(now));
        if (date.length() > 0) date = date.substring(0, 1).toUpperCase(loc) + date.substring(1);
        dateView.setText(date);
    }

    void showWeather() {
        if (!prefs.showWeather()) {
            weatherView.setVisibility(View.GONE);
            weatherSubView.setVisibility(View.GONE);
            return;
        }
        weatherView.setVisibility(View.VISIBLE);
        String cached = Weather.cached(ctx);
        if (cached != null) {
            applyWeather(cached);
            return;
        }
        if (weatherAsked) return;
        weatherAsked = true;
        Weather.load(ctx, new Weather.Callback() {
            @Override public void onResult(String line) {
                weatherAsked = false;
                if (line != null && prefs.showWeather()) applyWeather(line);
            }
        });
    }

    private void applyWeather(String raw) {
        String[] parts = raw.split("\n", 2);
        weatherView.setText(parts[0]);
        String sub = parts.length > 1 ? parts[1].trim() : "";
        if (!sub.isEmpty()) {
            weatherSubView.setText(sub);
            weatherSubView.setVisibility(View.VISIBLE);
        } else {
            weatherSubView.setText("");
            weatherSubView.setVisibility(View.GONE);
        }
        actions.onHeightChanged();
    }

    /** True when the box has live TV at all: sticks and most boxes do not. */
    private boolean hasTuner() {
        try {
            TvInputManager tim = (TvInputManager) ctx.getSystemService(Context.TV_INPUT_SERVICE);
            if (tim == null) return false;
            for (TvInputInfo info : tim.getTvInputList()) {
                if (info == null) continue;
                if (info.isPassthroughInput()) return true;
                String id = info.getId();
                if (id != null && id.matches(".*/HW\\d+$")) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private TextView pill(String glyph, String label, final Runnable action, boolean spaced) {
        return pill(ctx, prefs, glyph, label, action, spaced, new Runnable() {
            @Override public void run() { actions.onButtonFocused(); }
        });
    }

    static TextView pill(Context ctx, final Prefs prefs, String glyph, String label,
                         final Runnable action, boolean spaced, final Runnable onFocused) {
        TextView b = new TextView(ctx);
        b.setText(glyph.isEmpty() ? label : (glyph + "  " + label));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setTextColor(0xFFEDF1F7);
        b.setPadding(Ui.dp(ctx, 14), Ui.dp(ctx, 7), Ui.dp(ctx, 14), Ui.dp(ctx, 7));
        b.setFocusable(true);
        b.setClickable(true);
        b.setBackground(Ui.roundStroke(0x73161A22, Ui.dp(ctx, 20), Ui.dp(ctx, 1), 0x2EFFFFFF));
        if (spaced) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = Ui.dp(ctx, 10);
            b.setLayoutParams(lp);
        }
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                if (focused && onFocused != null) onFocused.run();
                v.setBackground(Ui.roundStroke(
                        focused ? 0xBF1E2936 : 0x73161A22,
                        Ui.dp(ctx, 20),
                        Ui.dp(ctx, focused ? 2 : 1),
                        focused ? Ui.accent(prefs) : 0x2EFFFFFF));
            }
        });
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        return b;
    }
}
