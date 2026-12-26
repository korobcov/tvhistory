package com.nsof.tvhistory;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewParent;

/** Colour schemes, sizing and common View helpers. */
final class Ui {

    static int dp(Context ctx, int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    static int dp(View view, int v) {
        return dp(view.getContext(), v);
    }

    static boolean isDescendant(View ancestor, View child) {
        if (ancestor == null || child == null) return false;
        if (child == ancestor) return true;
        ViewParent p = child.getParent();
        while (p != null) {
            if (p == ancestor) return true;
            p = p.getParent();
        }
        return false;
    }

    static GradientDrawable round(int fill, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radiusPx);
        return d;
    }

    static GradientDrawable roundStroke(int fill, float radiusPx, int strokeW, int strokeColor) {
        GradientDrawable d = round(fill, radiusPx);
        d.setStroke(strokeW, strokeColor);
        return d;
    }

    /** Arabic reads right to left: mirror the whole view tree when it is selected. */
    static void rtl(View root) {
        if (root == null) return;
        root.setLayoutDirection(T.isArabic()
                ? View.LAYOUT_DIRECTION_RTL
                : View.LAYOUT_DIRECTION_LOCALE);
    }

    static final class Theme {
        final String id;
        final String name;
        final int accent;        // focus frame, accents
        final int focusSurface;  // background of the focused row/card
        final int progress;      // how much is watched

        Theme(String id, String name, int accent, int focusSurface, int progress) {
            this.id = id;
            this.name = name;
            this.accent = accent;
            this.focusSurface = focusSurface;
            this.progress = progress;
        }
    }

    static final Theme[] THEMES = {
            new Theme("teal",   "Бирюзовая",  0xFF7FD8C9, 0xFF2E3A39, 0xFFFF2D2D),
            new Theme("blue",   "Синяя",      0xFF8FBCFF, 0xFF2A3752, 0xFFFF2D2D),
            new Theme("violet", "Фиолетовая", 0xFFC9A8FF, 0xFF372B4D, 0xFFFF2D2D),
            new Theme("amber",  "Янтарная",   0xFFFFC46B, 0xFF463722, 0xFFFF2D2D),
            new Theme("green",  "Зелёная",    0xFF9AE38A, 0xFF2C3D2A, 0xFFFF2D2D),
            new Theme("red",    "Красная",    0xFFFF8A80, 0xFF4A2A29, 0xFFFFC145),
    };

    static Theme of(Prefs prefs) {
        String id = prefs.theme();
        for (Theme t : THEMES) if (t.id.equals(id)) return t;
        return THEMES[0];
    }

    static int accent(Prefs prefs) { return of(prefs).accent; }

    static int focusSurface(Prefs prefs) { return of(prefs).focusSurface; }

    static int progress(Prefs prefs) { return of(prefs).progress; }

    static String[] names() {
        String[] out = new String[THEMES.length];
        for (int i = 0; i < THEMES.length; i++) out[i] = T.of(THEMES[i].name);
        return out;
    }

    static int indexOf(String id) {
        for (int i = 0; i < THEMES.length; i++) if (THEMES[i].id.equals(id)) return i;
        return 0;
    }

    private Ui() {}
}
