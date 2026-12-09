package com.nsof.tvhistory;

/** Colour schemes. One place, so the frame, the focus surface and the progress bar never clash. */
final class Ui {

    /** Arabic reads right to left: mirror the whole view tree when it is selected. */
    static void rtl(android.view.View root) {
        if (root == null) return;
        root.setLayoutDirection(T.isArabic()
                ? android.view.View.LAYOUT_DIRECTION_RTL
                : android.view.View.LAYOUT_DIRECTION_LOCALE);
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
