package com.nsof.tvhistory;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/** Settings for the whole app: what the shelves look like, where a press leads, TMDB and the cache. */
public class SettingsActivity extends Activity {

    private Prefs prefs;
    private LinearLayout root;
    private LinearLayout content;
    private View firstFocusable;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setBackgroundColor(0xFF16161A);
        scroll.setFocusable(false);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(48), dp(28), dp(48), dp(40));
        scroll.addView(content);
        setContentView(scroll);

        // A panel on the right edge, as wide as a fifth of the screen? No: half, and it slides in.
        android.view.Window w = getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF16161A));
            int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.52f);
            w.setLayout(width, LinearLayout.LayoutParams.MATCH_PARENT);
            w.setGravity(android.view.Gravity.END);
        }
        scroll.setTranslationX(getResources().getDisplayMetrics().widthPixels * 0.52f);
        scroll.post(new Runnable() {
            @Override public void run() {
                scroll.setTranslationX(scroll.getWidth());
                scroll.animate().translationX(0f).setDuration(220).start();
            }
        });
        rebuild();
    }

    /** Leaves the way it came in: sliding to the right edge, then closing. */
    private void closePanel() {
        View v = getWindow().getDecorView();
        v.animate().translationX(getResources().getDisplayMetrics().widthPixels * 0.52f)
                .setDuration(180)
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        SettingsActivity.super.finish();
                        overridePendingTransition(0, 0);
                    }
                }).start();
    }

    @Override public void onBackPressed() {
        closePanel();
    }

    private void rebuild() {
        content.setPadding(dp(44), dp(26), dp(44), dp(36));
        content.setBackgroundColor(0xFF16161A);
        content.removeAllViews();
        firstFocusable = null;

        TextView title = new TextView(this);
        title.setText("Настройки");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        title.setTextColor(0xFFF2F2F5);
        title.setPadding(dp(6), 0, 0, dp(10));
        content.addView(title);

        // — display —
        header("Отображение");
        row("Размер постеров", sizeName(prefs.posterSize()), new Runnable() {
            @Override public void run() {
                String next = Prefs.SMALL.equals(prefs.posterSize()) ? Prefs.MEDIUM
                        : Prefs.MEDIUM.equals(prefs.posterSize()) ? Prefs.LARGE : Prefs.SMALL;
                prefs.posterSize(next);
                rebuild();
            }
        });
        toggle("Метка приложения на постере", prefs.showAppLabel(), new Setter() {
            @Override public void set(boolean v) { prefs.showAppLabel(v); }
        });
        toggle("Сезон и серия на карточке", prefs.showEpisode(), new Setter() {
            @Override public void set(boolean v) { prefs.showEpisode(v); }
        });
        toggle("Полка «Продолжить просмотр»", prefs.showContinue(), new Setter() {
            @Override public void set(boolean v) { prefs.showContinue(v); }
        });
        toggle("Полки «Избранное»", prefs.showFavourites(), new Setter() {
            @Override public void set(boolean v) { prefs.showFavourites(v); }
        });
        toggle("Прятать рекламу Кинопоиска", prefs.hideKinopoiskAds(), new Setter() {
            @Override public void set(boolean v) { prefs.hideKinopoiskAds(v); }
        });

        // — shelves —
        header("Полки");
        row("Сортировка полок", shelfName(prefs.shelfSort()), new Runnable() {
            @Override public void run() {
                String cur = prefs.shelfSort();
                String next = Prefs.SORT_NAME.equals(cur) ? Prefs.SORT_COUNT
                        : Prefs.SORT_COUNT.equals(cur) ? Prefs.SORT_RECENT
                        : Prefs.SORT_RECENT.equals(cur) ? Prefs.SORT_MANUAL : Prefs.SORT_NAME;
                prefs.shelfSort(next);
                rebuild();
            }
        });
        row("«Продолжить просмотр»", prefs.continueFirst() ? "Сверху" : "Снизу", new Runnable() {
            @Override public void run() {
                prefs.continueFirst(!prefs.continueFirst());
                rebuild();
            }
        });
        hint("Вручную — нажать влево на первой карточке полки и расставить стрелками");
        row("Порядок внутри полки", shelfItemName(), new Runnable() {
            @Override public void run() {
                String cur = prefs.itemSort();
                String next = Prefs.SORT_RECENT.equals(cur) ? Prefs.SORT_NAME
                        : Prefs.SORT_NAME.equals(cur) ? Prefs.SORT_MANUAL : Prefs.SORT_RECENT;
                prefs.itemSort(next);
                rebuild();
            }
        });

        // — presses —
        header("Нажатия");
        row("ОК на карточке", prefs.clickOpensService() ? "Сразу в сервис" : "Страница фильма",
                new Runnable() {
                    @Override public void run() {
                        prefs.clickOpensService(!prefs.clickOpensService());
                        rebuild();
                    }
                });
        toggle("Долгое ОК: меню «Скрыть»", prefs.longPressHide(), new Setter() {
            @Override public void set(boolean v) { prefs.longPressHide(v); }
        });

        // — tmdb and cache —
        header("TMDB и кеш");
        row("Ключ TMDB", prefs.hasOwnKey() ? "свой" : "встроенный", new Runnable() {
            @Override public void run() { askKey(); }
        });
        if (prefs.hasOwnKey()) {
            row("Проверить ключ", "запрос", new Runnable() {
                @Override public void run() { checkKey(); }
            });
        }
        row("Язык данных TMDB", langName(), new Runnable() {
            @Override public void run() {
                String next = Prefs.LANG_SYSTEM.equals(prefs.langSetting()) ? Prefs.LANG_RU
                        : Prefs.LANG_RU.equals(prefs.langSetting()) ? Prefs.LANG_EN : Prefs.LANG_SYSTEM;
                prefs.langSetting(next);
                rebuild();
            }
        });
        row("Описания обновлять", ttlName(), new Runnable() {
            @Override public void run() {
                int d = prefs.metaTtlDays();
                int next = d == 14 ? 7 : d == 7 ? 30 : d == 30 ? 0 : 14;
                prefs.metaTtlDays(next);
                rebuild();
            }
        });
        row("Кеш картинок", usedCache() + " из " + prefs.imageCacheMb() + " МБ", new Runnable() {
            @Override public void run() { askClearCache(); }
        });

        // — hidden —
        final HideStore hidden = new HideStore(this);
        if (hidden.count() > 0) {
            header("Скрытое");
            row("Вернуть все скрытые", String.valueOf(hidden.count()), new Runnable() {
                @Override public void run() {
                    hidden.clear();
                    rebuild();
                }
            });
        }

        if (firstFocusable != null) {
            final View f = firstFocusable;
            f.post(new Runnable() {
                @Override public void run() { f.requestFocus(); }
            });
        }
    }

    // — rows —

    private void header(String text) {
        TextView h = new TextView(this);
        h.setText(text);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        h.setTextColor(0xFF8C8C96);
        h.setPadding(dp(6), dp(22), 0, dp(8));
        content.addView(h);
    }

    private void toggle(String label, final boolean value, final Setter setter) {
        row(label, value ? "Да" : "Нет", new Runnable() {
            @Override public void run() {
                setter.set(!value);
                rebuild();
            }
        });
    }

    private void row(String label, String value, final Runnable action) {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setFocusable(true);
        line.setClickable(true);
        line.setPadding(dp(18), dp(14), dp(18), dp(14));
        line.setBackground(face(false));

        TextView name = new TextView(this);
        name.setText(label);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        name.setTextColor(0xFFE8E8EA);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        line.addView(name);

        TextView val = new TextView(this);
        val.setText(value);
        val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        val.setTextColor(0xFF9C9CA6);
        line.addView(val);

        line.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        line.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
            }
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        line.setLayoutParams(lp);
        content.addView(line);
        if (firstFocusable == null) firstFocusable = line;
    }

    private void hint(String text) {
        TextView h = new TextView(this);
        h.setText(text);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        h.setTextColor(0xFF7C7C85);
        h.setPadding(dp(6), 0, 0, dp(10));
        content.addView(h);
    }

    private GradientDrawable face(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(10));
        d.setStroke(dp(2), focused ? 0xFFFFFFFF : 0xFF2E2E36);
        d.setColor(focused ? 0xFF2F2F38 : 0xFF1B1B20);
        return d;
    }

    // — dialogs —

    private void askKey() {
        final Dialog d = new Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(28), dp(22), dp(28), dp(22));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1B1B1F);
        bg.setCornerRadius(dp(14));
        box.setBackground(bg);

        TextView t = new TextView(this);
        t.setText("Ключ TMDB API");
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(0xFFF2F2F5);
        box.addView(t);

        TextView hint = new TextView(this);
        hint.setText("Пусто — используется встроенный из сборки");
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hint.setTextColor(0xFF8C8C96);
        hint.setPadding(0, dp(6), 0, dp(12));
        box.addView(hint);

        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(prefs.hasOwnKey()
                ? prefs.sp.getString("tmdb_key", "") : "");
        input.setHint("например 0123456789abcdef0123456789abcdef");
        input.setTextColor(0xFFE8E8EA);
        input.setHintTextColor(0xFF6E6E78);
        box.addView(input);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, dp(16), 0, 0);

        View save = dialogButton("Сохранить");
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                prefs.tmdbKey(input.getText().toString());
                d.dismiss();
                rebuild();
            }
        });
        buttons.addView(save);

        View cancel = dialogButton("Отмена");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(12);
        cancel.setLayoutParams(lp);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        buttons.addView(cancel);
        box.addView(buttons);

        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            d.getWindow().setLayout(dp(760), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        d.show();
        input.requestFocus();
    }

    private void checkKey() {
        Toast.makeText(this, "Проверяю…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final boolean ok = Tmdb.checkKey(SettingsActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(SettingsActivity.this,
                                ok ? "Ключ рабочий" : "Ключ не принят TMDB", Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private void askClearCache() {
        final Dialog d = new Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(28), dp(22), dp(28), dp(22));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1B1B1F);
        bg.setCornerRadius(dp(14));
        box.setBackground(bg);

        TextView t = new TextView(this);
        t.setText("Очистить кеш картинок?");
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(0xFFF2F2F5);
        box.addView(t);

        TextView sub = new TextView(this);
        sub.setText("Постеры загрузятся заново при следующем запуске");
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        sub.setTextColor(0xFF9C9CA6);
        sub.setPadding(0, dp(8), 0, dp(16));
        box.addView(sub);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);

        View ok = dialogButton("Очистить");
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                clearImageCache();
                d.dismiss();
                rebuild();
            }
        });
        buttons.addView(ok);

        View cancel = dialogButton("Отмена");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(12);
        cancel.setLayoutParams(lp);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        buttons.addView(cancel);
        box.addView(buttons);

        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            d.getWindow().setLayout(dp(680), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        d.show();
        ok.requestFocus();
    }

    private View dialogButton(String label) {
        final TextView b = new TextView(this);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(26), dp(13), dp(26), dp(13));
        b.setFocusable(true);
        b.setClickable(true);
        b.setTextColor(0xFFE8E8EA);
        b.setBackground(face(false));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                b.setBackground(face(focused));
                b.setTextColor(focused ? 0xFFFFFFFF : 0xFFE8E8EA);
            }
        });
        return b;
    }

    // — helpers —

    private void clearImageCache() {
        File dir = new File(getCacheDir(), "img");
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
        ImageLoader.clearMemory();
    }

    private String usedCache() {
        File dir = new File(getCacheDir(), "img");
        File[] files = dir.listFiles();
        long total = 0;
        if (files != null) for (File f : files) total += f.length();
        return (total / (1024 * 1024)) + " МБ";
    }

    private String sizeName(String v) {
        return Prefs.SMALL.equals(v) ? "Маленькие" : Prefs.LARGE.equals(v) ? "Большие" : "Средние";
    }

    private String shelfName(String v) {
        return Prefs.SORT_MANUAL.equals(v) ? "Вручную"
                : Prefs.SORT_COUNT.equals(v) ? "По количеству"
                : Prefs.SORT_RECENT.equals(v) ? "По свежести" : "По названию";
    }

    private String shelfItemName() {
        String v = prefs.itemSort();
        return Prefs.SORT_MANUAL.equals(v) ? "Вручную"
                : Prefs.SORT_NAME.equals(v) ? "По названию" : "По свежести";
    }

    private String ttlName() {
        int d = prefs.metaTtlDays();
        return d <= 0 ? "Никогда" : d + " дней";
    }

    private String langName() {
        String set = prefs.langSetting();
        if (Prefs.LANG_RU.equals(set)) return "Русский";
        if (Prefs.LANG_EN.equals(set)) return "Английский";
        return "Как в системе (" + prefs.tmdbLanguage() + ")";
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    interface Setter { void set(boolean value); }
}
