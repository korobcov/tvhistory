package com.nsof.tvhistory;

import android.app.Activity;
import android.app.Dialog;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Settings. Every row that has a choice opens a list of the options with the current one marked —
 * Google's guidance for TV settings — instead of cycling through values on press.
 */
public class SettingsActivity extends Activity {

    private Prefs prefs;
    private LinearLayout content;
    private View firstFocusable;
    private final Map<String, View> rowViews = new HashMap<>();
    /** Row to put the focus back on after a rebuild: pressing a setting should not throw you to the top. */
    private String focusRow;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setBackgroundColor(0xFF16161A);
        scroll.setFocusable(false);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(44), dp(26), dp(44), dp(36));
        scroll.addView(content);
        setContentView(scroll);

        android.view.Window w = getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0xFF16161A));
            int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.52f);
            w.setLayout(width, LinearLayout.LayoutParams.MATCH_PARENT);
            w.setGravity(Gravity.END);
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

    @Override public void onBackPressed() {
        View v = getWindow().getDecorView();
        v.animate().translationX(getResources().getDisplayMetrics().widthPixels * 0.52f)
                .setDuration(180).start();
        v.postDelayed(new Runnable() {
            @Override public void run() { finish(); }
        }, 190);
    }

    // — building —

    private void rebuild() {
        content.removeAllViews();
        rowViews.clear();
        firstFocusable = null;

        TextView title = new TextView(this);
        title.setText("Настройки");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        title.setTextColor(0xFFF2F2F5);
        title.setPadding(dp(6), 0, 0, dp(10));
        content.addView(title);

        header("Отображение");
        choice("Размер постеров", new String[]{"Маленькие", "Средние", "Большие"},
                sizeIndex(), new Picker() {
                    @Override public void pick(int i) {
                        prefs.posterSize(i == 0 ? Prefs.SMALL : i == 2 ? Prefs.LARGE : Prefs.MEDIUM);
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

        header("Полки");
        choice("Сортировка полок", new String[]{"По названию", "По количеству", "По свежести", "Вручную"},
                shelfSortIndex(), new Picker() {
                    @Override public void pick(int i) {
                        prefs.shelfSort(i == 1 ? Prefs.SORT_COUNT
                                : i == 2 ? Prefs.SORT_RECENT
                                : i == 3 ? Prefs.SORT_MANUAL : Prefs.SORT_NAME);
                    }
                });
        choice("«Продолжить просмотр»", new String[]{"Сверху", "Снизу"},
                prefs.continueFirst() ? 0 : 1, new Picker() {
                    @Override public void pick(int i) { prefs.continueFirst(i == 0); }
                });
        choice("Порядок внутри полки", new String[]{"По свежести", "По названию", "Вручную"},
                itemSortIndex(), new Picker() {
                    @Override public void pick(int i) {
                        prefs.itemSort(i == 1 ? Prefs.SORT_NAME
                                : i == 2 ? Prefs.SORT_MANUAL : Prefs.SORT_RECENT);
                    }
                });
        hint("«Вручную» расставляется на главном экране: влево на первой карточке, затем ↑↓ и ОК");

        header("Нажатия");
        choice("ОК на карточке", new String[]{"Страница фильма", "Сразу в сервис"},
                prefs.clickOpensService() ? 1 : 0, new Picker() {
                    @Override public void pick(int i) { prefs.clickOpensService(i == 1); }
                });
        toggle("Долгое ОК: меню «Скрыть»", prefs.longPressHide(), new Setter() {
            @Override public void set(boolean v) { prefs.longPressHide(v); }
        });

        header("TMDB и кеш");
        row("Ключ TMDB", prefs.hasOwnKey() ? "свой" : "встроенный", new Runnable() {
            @Override public void run() { askKey(); }
        });
        if (prefs.hasOwnKey()) {
            row("Проверить ключ", "запрос", new Runnable() {
                @Override public void run() { checkKey(); }
            });
        }
        choice("Язык данных TMDB", new String[]{"Как в системе", "Русский", "Английский"},
                langIndex(), new Picker() {
                    @Override public void pick(int i) {
                        prefs.langSetting(i == 1 ? Prefs.LANG_RU
                                : i == 2 ? Prefs.LANG_EN : Prefs.LANG_SYSTEM);
                    }
                });
        choice("Описания обновлять", new String[]{"7 дней", "14 дней", "30 дней", "Никогда"},
                ttlIndex(), new Picker() {
                    @Override public void pick(int i) {
                        prefs.metaTtlDays(i == 0 ? 7 : i == 1 ? 14 : i == 2 ? 30 : 0);
                    }
                });
        row("Кеш картинок", usedCache() + " из " + prefs.imageCacheMb() + " МБ", new Runnable() {
            @Override public void run() { askClearCache(); }
        });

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

        View target = focusRow == null ? null : rowViews.get(focusRow);
        if (target == null) target = firstFocusable;
        focusRow = null;
        if (target != null) {
            final View f = target;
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

    private void hint(String text) {
        TextView h = new TextView(this);
        h.setText(text);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        h.setTextColor(0xFF7C7C85);
        h.setPadding(dp(6), 0, 0, dp(10));
        content.addView(h);
    }

    private void toggle(String label, final boolean value, final Setter setter) {
        choice(label, new String[]{"Да", "Нет"}, value ? 0 : 1, new Picker() {
            @Override public void pick(int i) { setter.set(i == 0); }
        });
    }

    /** A row that opens a list of options; the current one is marked in the list. */
    private void choice(final String label, final String[] options, final int current, final Picker picker) {
        row(label, options[current], new Runnable() {
            @Override public void run() { showOptions(label, options, current, picker); }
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
            @Override public void onFocusChange(View v, boolean focused) { v.setBackground(face(focused)); }
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        line.setLayoutParams(lp);
        content.addView(line);
        rowViews.put(label, line);
        if (firstFocusable == null) firstFocusable = line;
    }

    /** The list of options, as a dialog with the current value ticked. */
    private void showOptions(final String label, final String[] options, int current, final Picker picker) {
        final Dialog dialog = new Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(26), dp(22), dp(26), dp(20));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1B1B1F);
        bg.setCornerRadius(dp(14));
        box.setBackground(bg);

        TextView title = new TextView(this);
        title.setText(label);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        title.setTextColor(0xFFF2F2F5);
        title.setPadding(dp(6), 0, 0, dp(12));
        box.addView(title);

        View currentView = null;
        for (int i = 0; i < options.length; i++) {
            final int index = i;
            final TextView option = new TextView(this);
            option.setText((i == current ? "✓  " : "     ") + options[i]);
            option.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
            option.setTextColor(i == current ? 0xFFF2F2F5 : 0xFFD6D6DE);
            option.setPadding(dp(16), dp(13), dp(16), dp(13));
            option.setFocusable(true);
            option.setClickable(true);
            option.setBackground(face(false));
            option.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    v.setBackground(face(focused));
                    ((TextView) v).setTextColor(focused ? 0xFF101014 : 0xFFD6D6DE);
                }
            });
            option.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    picker.pick(index);
                    dialog.dismiss();
                    focusRow = label;
                    rebuild();
                }
            });
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            olp.bottomMargin = dp(4);
            option.setLayoutParams(olp);
            box.addView(option);
            if (i == current) currentView = option;
        }

        dialog.setContentView(box);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            dialog.getWindow().setLayout(dp(560), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
        if (currentView != null) currentView.requestFocus();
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
        input.setText(prefs.hasOwnKey() ? prefs.sp.getString("tmdb_key", "") : "");
        input.setHint("0123456789abcdef0123456789abcdef");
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
                focusRow = "Ключ TMDB";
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
                focusRow = "Кеш картинок";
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
                b.setTextColor(focused ? 0xFF101014 : 0xFFE8E8EA);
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

    private int sizeIndex() {
        String v = prefs.posterSize();
        return Prefs.SMALL.equals(v) ? 0 : Prefs.LARGE.equals(v) ? 2 : 1;
    }

    private int shelfSortIndex() {
        String v = prefs.shelfSort();
        return Prefs.SORT_COUNT.equals(v) ? 1 : Prefs.SORT_RECENT.equals(v) ? 2
                : Prefs.SORT_MANUAL.equals(v) ? 3 : 0;
    }

    private int itemSortIndex() {
        String v = prefs.itemSort();
        return Prefs.SORT_NAME.equals(v) ? 1 : Prefs.SORT_MANUAL.equals(v) ? 2 : 0;
    }

    private int langIndex() {
        String v = prefs.langSetting();
        return Prefs.LANG_RU.equals(v) ? 1 : Prefs.LANG_EN.equals(v) ? 2 : 0;
    }

    private int ttlIndex() {
        int d = prefs.metaTtlDays();
        return d == 7 ? 0 : d == 14 ? 1 : d == 30 ? 2 : 3;
    }

    private GradientDrawable face(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(10));
        d.setStroke(dp(2), focused ? 0xFFFFFFFF : 0xFF2E2E36);
        d.setColor(focused ? 0xFF2F2F38 : 0xFF1B1B20);
        return d;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    interface Setter { void set(boolean value); }

    interface Picker { void pick(int index); }
}
