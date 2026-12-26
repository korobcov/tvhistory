package com.nsof.tvhistory;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** On-screen TV keyboard with RU / EN / AR / symbols layouts and predictable D-pad focus. */
final class TvKeyboard {

    static final int LAYOUT_RU = 0, LAYOUT_EN = 1, LAYOUT_AR = 2, LAYOUT_SYM = 3;

    private static final String[] DIGITS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"};
    private static final String[][] ROWS_RU = {
            {"Й", "Ц", "У", "К", "Е", "Н", "Г", "Ш", "Щ", "З", "Х", "Ъ"},
            {"Ф", "Ы", "В", "А", "П", "Р", "О", "Л", "Д", "Ж", "Э"},
            {"Я", "Ч", "С", "М", "И", "Т", "Ь", "Б", "Ю"}
    };
    private static final String[][] ROWS_EN = {
            {"Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P"},
            {"A", "S", "D", "F", "G", "H", "J", "K", "L"},
            {"Z", "X", "C", "V", "B", "N", "M"}
    };
    private static final String[][] ROWS_AR = {
            {"ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "د"},
            {"ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط"},
            {"ئ", "ء", "ؤ", "ر", "لا", "ى", "ة", "و", "ز", "ظ"}
    };
    private static final String[][] ROWS_SYM = {
            {"!", "@", "#", "$", "%", "^", "&", "*", "(", ")"},
            {"-", "_", "+", "=", "/", "\\", ":", ";", "\"", "'"},
            {"<", ">", "[", "]", "{", "}", "|", "~", ",", ".", "?"}
    };

    interface Listener {
        void onChar(String s);
        void onBackspace();
    }

    private final Context ctx;
    private final Prefs prefs;
    private final LinearLayout container;
    private final Listener listener;
    private int layout;
    private int lastLetters;
    private View firstKey;

    TvKeyboard(Context ctx, Prefs prefs, LinearLayout container, int initialLayout, Listener listener) {
        this.ctx = ctx;
        this.prefs = prefs;
        this.container = container;
        this.layout = initialLayout;
        this.lastLetters = initialLayout == LAYOUT_SYM ? LAYOUT_RU : initialLayout;
        this.listener = listener;
        build();
    }

    View firstKey() {
        return firstKey;
    }

    void focusFirst() {
        if (firstKey != null) firstKey.requestFocus();
    }

    void build() {
        container.removeAllViews();
        firstKey = null;
        container.addView(keyRow(DIGITS));
        for (String[] row : contentRows()) {
            container.addView(keyRow(row));
        }
        container.addView(actionRow());
    }

    private String[][] contentRows() {
        switch (layout) {
            case LAYOUT_EN: return ROWS_EN;
            case LAYOUT_AR: return ROWS_AR;
            case LAYOUT_SYM: return ROWS_SYM;
            default: return ROWS_RU;
        }
    }

    private LinearLayout keyRow(String[] row) {
        LinearLayout line = new LinearLayout(ctx);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_HORIZONTAL);
        line.setPadding(0, 0, 0, Ui.dp(ctx, 6));
        for (int i = 0; i < row.length; i++) {
            final String ch = row[i];
            View k = key(ch, new Runnable() {
                @Override public void run() { listener.onChar(ch); }
            });
            LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(Ui.dp(ctx, 62), Ui.dp(ctx, 58));
            if (i > 0) klp.setMarginStart(Ui.dp(ctx, 6));
            line.addView(k, klp);
        }
        return line;
    }

    private LinearLayout actionRow() {
        LinearLayout line = new LinearLayout(ctx);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_HORIZONTAL);

        View lang = key(langLabel(), new Runnable() {
            @Override public void run() { toggleLang(); }
        });
        line.addView(lang, new LinearLayout.LayoutParams(Ui.dp(ctx, 92), Ui.dp(ctx, 58)));

        View space = key(T.of("Пробел"), new Runnable() {
            @Override public void run() { listener.onChar(" "); }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, Ui.dp(ctx, 58), 1f);
        slp.setMarginStart(Ui.dp(ctx, 8));
        slp.setMarginEnd(Ui.dp(ctx, 8));
        line.addView(space, slp);

        View backspace = key("⌫", new Runnable() {
            @Override public void run() { listener.onBackspace(); }
        });
        line.addView(backspace, new LinearLayout.LayoutParams(Ui.dp(ctx, 92), Ui.dp(ctx, 58)));

        View sym = key(symLabel(), new Runnable() {
            @Override public void run() { toggleSym(); }
        });
        LinearLayout.LayoutParams sylp = new LinearLayout.LayoutParams(Ui.dp(ctx, 92), Ui.dp(ctx, 58));
        sylp.setMarginStart(Ui.dp(ctx, 5));
        line.addView(sym, sylp);
        return line;
    }

    private View key(String label, final Runnable action) {
        View k = keyButton(ctx, prefs, label, action);
        if (firstKey == null) firstKey = k;
        return k;
    }

    static View keyButton(final Context ctx, final Prefs prefs, String label, final Runnable action) {
        TextView k = new TextView(ctx);
        k.setText(label);
        k.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        k.setTextColor(0xFFF5F7FA);
        k.setGravity(Gravity.CENTER);
        k.setFocusable(true);
        k.setClickable(true);
        k.setBackground(buttonFace(ctx, prefs, false));
        k.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(buttonFace(ctx, prefs, focused));
            }
        });
        k.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        return k;
    }

    private int nextLettersLayout(int current) {
        if (current == LAYOUT_RU) return LAYOUT_EN;
        if (current == LAYOUT_EN) return LAYOUT_AR;
        return LAYOUT_RU;
    }

    private String langLabel() {
        int next = layout == LAYOUT_SYM ? lastLetters : nextLettersLayout(layout);
        if (next == LAYOUT_EN) return "EN";
        if (next == LAYOUT_AR) return "AR";
        return "RU";
    }

    private String symLabel() {
        if (layout == LAYOUT_SYM) {
            if (lastLetters == LAYOUT_EN) return "ABC";
            if (lastLetters == LAYOUT_AR) return "أبج";
            return "АБВ";
        }
        return "?!#";
    }

    private void toggleLang() {
        if (layout == LAYOUT_SYM) {
            layout = lastLetters;
        } else {
            layout = nextLettersLayout(layout);
            lastLetters = layout;
        }
        build();
        focusFirst();
    }

    private void toggleSym() {
        if (layout == LAYOUT_SYM) {
            layout = lastLetters;
        } else {
            lastLetters = layout;
            layout = LAYOUT_SYM;
        }
        build();
        focusFirst();
    }

    private static GradientDrawable buttonFace(Context ctx, Prefs prefs, boolean focused) {
        return Ui.roundStroke(focused ? 0xFF263647 : 0xD91E2630,
                Ui.dp(ctx, 14), Ui.dp(ctx, focused ? 3 : 1), focused ? Ui.accent(prefs) : 0x26FFFFFF);
    }
}
