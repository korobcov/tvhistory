package com.nsof.tvhistory;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Settings in a narrow panel on the right. The first level lists the sections; pressing one drills
 * into its rows, and Back goes up to the list again (and only from the list does it close the panel).
 */
public class SettingsActivity extends Activity {

    private static final String[] SECTIONS =
            {T.of("Отображение"), T.of("Полки"), T.of("Пульт"), T.of("Метаданные"), T.of("Скрытое"), T.of("О приложении")};

    private Prefs prefs;
    private final java.util.Map<String, View> shelfUp = new java.util.HashMap<>();
    private final java.util.Map<String, View> shelfDown = new java.util.HashMap<>();
    private String pendingShelfFocus;
    private String orderMovingId;
    private final Map<String, View> orderRows = new HashMap<>();
    private boolean pendingShelfFocusDown;
    private LinearLayout rows;
    /** Holds nothing but the shelf rows, so a move can swap two children instead of a rebuild. */
    private LinearLayout shelfBox;
    private ScrollView scroller;
    private TextView title;
    private View panel;

    /** 0 — the list of sections, 1 — the rows of {@link #section}. */
    private int level;
    private int section;
    private String focusRow;
    private int focusSectionItem = -1;
    private View firstRow;
    /** The value picker, shown as its own page of the panel like the Lampa settings do. */
    private String choiceLabel;
    private String[] choiceOptions;
    private int choiceCurrent;
    private Picker choicePicker;
    private final java.util.List<View> optionViews = new java.util.ArrayList<>();

    private final Map<String, View> rowViews = new HashMap<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        T.init(prefs);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xEB1C1B1F);
        // The panel runs edge to edge: a highlighted row covers its full width, the way the Lampa
        // settings do. The inset lives inside the rows instead.
        box.setPadding(0, dp(26), 0, dp(30));

        title = new TextView(this);
        title.setText(T.of("Настройки"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTextColor(0xFFF2F2F5);
        title.setPadding(dp(28), 0, dp(28), dp(14));
        box.addView(title);

        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        scroller = new ScrollView(this);
        scroller.setFocusable(false);
        scroller.addView(rows, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        box.addView(scroller, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        panel = box;

        // The window is the whole screen and stays transparent: the panel is the only thing drawn,
        // exactly as wide as the shelf list, so the two line up and the shelves show through it.
        android.widget.FrameLayout host = new android.widget.FrameLayout(this);
        host.addView(box, new android.widget.FrameLayout.LayoutParams(
                dp(300), android.widget.FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END));
        setContentView(host);

        android.view.Window w = getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT);
        }
        box.setTranslationX(dp(300));
        box.post(new Runnable() {
            @Override public void run() {
                box.setTranslationX(dp(300));
                box.animate().translationX(0f).setDuration(220).start();
            }
        });
        rebuild();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        // The picked-up shelf follows Up/Down; handled here so the scrolling parent cannot take it.
        if (level == 3 && orderMovingId != null && e.getAction() == KeyEvent.ACTION_DOWN) {
            int code = e.getKeyCode();
            if (code == KeyEvent.KEYCODE_DPAD_UP) {
                moveOrderRow(orderMovingId, -1);
                return true;
            }
            if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
                moveOrderRow(orderMovingId, 1);
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    private static final int REQ_WALLPAPER = 41;

    private void pickWallpaper() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, REQ_WALLPAPER);
        } catch (Throwable e) {
            Toast.makeText(this, T.of("Не удалось открыть выбор файла"), Toast.LENGTH_SHORT).show();
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != REQ_WALLPAPER || result != RESULT_OK || data == null || data.getData() == null) return;
        try {
            boolean ok = Wallpaper.save(this, getContentResolver().openInputStream(data.getData()));
            Toast.makeText(this, ok ? T.of("Обои сохранены") : T.of("Не удалось сохранить"),
                    Toast.LENGTH_SHORT).show();
            rebuild();
        } catch (Throwable e) {
            Toast.makeText(this, T.of("Не удалось сохранить"), Toast.LENGTH_SHORT).show();
        }
    }

    @Override public void onBackPressed() {
        if (level == 2) {
            level = 1;
            focusRow = choiceLabel;
            rebuild();
            return;
        }
        if (level == 4) {
            level = 1;
            focusRow = T.of("Приложения на полке");
            rebuild();
            return;
        }
        if (level == 3) {
            orderMovingId = null;
            level = 1;
            focusRow = T.of("Изменить порядок полок");
            rebuild();
            return;
        }
        if (level == 1) {
            focusSectionItem = section;
            level = 0;
            rebuild();
            return;
        }
        View v = panel;
        v.animate().translationX(dp(300))
                .setDuration(180).start();
        v.postDelayed(new Runnable() {
            @Override public void run() { finish(); }
        }, 190);
    }

    // — building —

    private void rebuild() {
        rows.removeAllViews();
        rowViews.clear();
        optionViews.clear();
        firstRow = null;

        if (level == 0) {
            title.setText(T.of("Настройки"));
            for (int i = 0; i < SECTIONS.length; i++) sectionRow(i);
        } else if (level == 2) {
            title.setText(T.of("Выбрать"));
            for (int i = 0; i < choiceOptions.length; i++) optionRow(i);
        } else if (level == 3) {
            title.setText(T.of("Порядок полок"));
            buildOrderRows();
        } else if (level == 4) {
            title.setText(T.of("Приложения на полке"));
            buildAppsRows();
        } else {
            title.setText(SECTIONS[section]);
            buildSectionRows();
        }

        View target = null;
        if (focusRow != null) target = rowViews.get(focusRow);
        focusRow = null;
        if (target == null && level == 0 && focusSectionItem >= 0) {
            target = rowViews.get(SECTIONS[focusSectionItem]);
        }
        focusSectionItem = -1;
        if (target == null) target = firstRow;
        if (level == 2 && !optionViews.isEmpty()) {
            target = optionViews.get(Math.max(0, Math.min(choiceCurrent, optionViews.size() - 1)));
        }
        if (target != null) {
            final View f = target;
            f.post(new Runnable() {
                @Override public void run() { f.requestFocus(); }
            });
        }
    }

    private void sectionRow(final int index) {
        row(SECTIONS[index], null, new Runnable() {
            @Override public void run() {
                section = index;
                level = 1;
                rebuild();
            }
        });
    }

    /** Every language is written in itself, the way the system pickers do it. */
    private static final String LANG_RU = "Русский";
    private static final String LANG_EN = "English";
    private static final String LANG_AR = "العربية";
    private static final String LANG_KK = "Қазақша";

    private void buildSectionRows() {
        shelfUp.clear();
        shelfDown.clear();
        switch (section) {
            case 0:
                group(T.of("Фон"));
                row(T.of("Обои"), Wallpaper.has(this) ? T.of("выбраны") : T.of("нет"),
                        new Runnable() {
                            @Override public void run() { pickWallpaper(); }
                        });
                if (Wallpaper.has(this)) {
                    row(T.of("Убрать обои"), null, new Runnable() {
                        @Override public void run() {
                            Wallpaper.clear(SettingsActivity.this);
                            rebuild();
                        }
                    });
                }
                group(T.of("Интерфейс"));
                choice(T.of("Язык интерфейса"),
                        new String[]{T.of("Как в системе"), LANG_RU, LANG_EN, LANG_AR},
                        uiLangIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.uiLang(i == 1 ? Prefs.LANG_RU
                                        : i == 2 ? Prefs.LANG_EN
                                        : i == 3 ? Prefs.LANG_AR : Prefs.LANG_SYSTEM);
                                T.init(prefs);
                            }
                        });
                choice(T.of("Цветовая схема"), Ui.names(), Ui.indexOf(prefs.theme()), new Picker() {
                    @Override public void pick(int i) { prefs.theme(Ui.THEMES[i].id); }
                });
                group(T.of("Постеры"));
                choice(T.of("Размер постеров"), new String[]{T.of("Маленькие"), T.of("Средние"), T.of("Большие")},
                        sizeIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.posterSize(i == 0 ? Prefs.SMALL : i == 2 ? Prefs.LARGE : Prefs.MEDIUM);
                            }
                        });
                toggle(T.of("Метка приложения на постере"), prefs.showAppLabel(), new Setter() {
                    @Override public void set(boolean v) { prefs.showAppLabel(v); }
                });
                toggle(T.of("Сезон и серия на карточке"), prefs.showEpisode(), new Setter() {
                    @Override public void set(boolean v) { prefs.showEpisode(v); }
                });
                group(T.of("Кинопоиск"));
                toggle(T.of("Прятать рекламу Кинопоиска"), prefs.hideKinopoiskAds(), new Setter() {
                    @Override public void set(boolean v) { prefs.hideKinopoiskAds(v); }
                });
                break;

            case 1:
                choice(T.of("Сортировка полок"),
                        new String[]{T.of("По названию"), T.of("По количеству"), T.of("По свежести"), T.of("Вручную")},
                        shelfSortIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.shelfSort(i == 1 ? Prefs.SORT_COUNT
                                        : i == 2 ? Prefs.SORT_RECENT
                                        : i == 3 ? Prefs.SORT_MANUAL : Prefs.SORT_NAME);
                            }
                        });
                choice(T.of("«Продолжить просмотр»"), new String[]{T.of("Сверху"), T.of("Снизу")},
                        prefs.continueFirst() ? 0 : 1, new Picker() {
                            @Override public void pick(int i) { prefs.continueFirst(i == 0); }
                        });
                choice(T.of("Порядок внутри полки"),
                        new String[]{T.of("По свежести"), T.of("По названию"), T.of("Вручную")},
                        itemSortIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.itemSort(i == 1 ? Prefs.SORT_NAME
                                        : i == 2 ? Prefs.SORT_MANUAL : Prefs.SORT_RECENT);
                            }
                        });
                group(T.of("Порядок"));
                row(T.of("Изменить порядок полок"), null, new Runnable() {
                    @Override public void run() {
                        level = 3;
                        rebuild();
                    }
                });
                row(T.of("Приложения на полке"), null, new Runnable() {
                    @Override public void run() {
                        level = 4;
                        rebuild();
                    }
                });
                group(T.of("Какие полки показывать"));
                for (final String[] shelf : orderedShelves()) {
                    switchRow(shelf[1], !prefs.shelfHidden(shelf[0]), new Setter() {
                        @Override public void set(boolean v) { prefs.shelfHidden(shelf[0], !v); }
                    });
                }
                break;

            case 2:
                choice(T.of("ОК на карточке"), new String[]{T.of("Страница фильма"), T.of("Сразу в сервис")},
                        prefs.clickOpensService() ? 1 : 0, new Picker() {
                            @Override public void pick(int i) { prefs.clickOpensService(i == 1); }
                        });
                toggle(T.of("Долгое ОК: меню «Скрыть»"), prefs.longPressHide(), new Setter() {
                    @Override public void set(boolean v) { prefs.longPressHide(v); }
                });
                break;

            case 3:
                group(T.of("Ключ и прокси"));
                row(T.of("Ключ TMDB"), prefs.hasOwnKey() ? T.of("свой") : T.of("встроенный"), new Runnable() {
                    @Override public void run() {
                        askKey("Ключ TMDB API", "Пусто — используется встроенный из сборки",
                                prefs.hasOwnKey() ? prefs.sp.getString("tmdb_key", "") : "",
                                new KeySaver() {
                                    @Override public void save(String key) { prefs.tmdbKey(key); }
                                }, "Ключ TMDB");
                    }
                });
                row(T.of("Ключ OMDb"), prefs.omdbKey().isEmpty() ? T.of("нет") : T.of("свой"),
                        new Runnable() {
                            @Override public void run() {
                                askKey("Ключ OMDb API", "Пусто — рейтинги IMDb и Rotten Tomatoes не показываются",
                                        prefs.omdbKey(), new KeySaver() {
                                            @Override public void save(String key) { prefs.omdbKey(key); }
                                        }, "Ключ OMDb");
                            }
                        });
                if (prefs.hasOwnKey()) {
                    row(T.of("Проверить ключ"), T.of("запрос"), new Runnable() {
                        @Override public void run() { checkKey(); }
                    });
                }
                choice(T.of("Прокси TMDB"),
                        new String[]{T.of("Автоматически"), T.of("Только через прокси"), T.of("Выключено")},
                        proxyIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.tmdbProxy(i == 1 ? Proxy.MODE_ON
                                        : i == 2 ? Proxy.MODE_OFF : Proxy.MODE_AUTO);
                            }
                        });
                row(T.of("Источник данных"),
                        sourceName(Proxy.currentApi(prefs) != null && !Proxy.currentApi(prefs).isEmpty()
                                ? Proxy.currentApi(prefs) : prefs.goodApiBase()), null);
                hint(T.of("Если адрес TMDB не отвечает, приложение само переключается на зеркала"));
                row(T.of("Свой прокси API"),
                        prefs.tmdbApiProxy().isEmpty() ? T.of("не задан") : prefs.tmdbApiProxy(),
                        new Runnable() {
                            @Override public void run() { askProxy(false); }
                        });
                row(T.of("Свой прокси картинок"),
                        prefs.tmdbImageProxy().isEmpty() ? T.of("не задан") : prefs.tmdbImageProxy(),
                        new Runnable() {
                            @Override public void run() { askProxy(true); }
                        });
                choice(T.of("Язык данных TMDB"),
                        new String[]{T.of("Как в системе"), LANG_RU, LANG_EN, LANG_AR},
                        langIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.langSetting(i == 1 ? Prefs.LANG_RU
                                        : i == 2 ? Prefs.LANG_EN
                                        : i == 3 ? Prefs.LANG_AR : Prefs.LANG_SYSTEM);
                            }
                        });
                group(T.of("Какие рейтинги показывать"));
                switchRow(T.of("TMDB"), prefs.showTmdb(), new Setter() {
                    @Override public void set(boolean v) { prefs.showTmdb(v); }
                });
                switchRow(T.of("IMDb"), prefs.showImdb(), new Setter() {
                    @Override public void set(boolean v) { prefs.showImdb(v); }
                });
                switchRow(T.of("Rotten Tomatoes"), prefs.showRt(), new Setter() {
                    @Override public void set(boolean v) { prefs.showRt(v); }
                });
                switchRow(T.of("Metacritic"), prefs.showMeta(), new Setter() {
                    @Override public void set(boolean v) { prefs.showMeta(v); }
                });
                group(T.of("Погода"));
                row(T.of("Город"), prefs.geoCity().isEmpty() ? T.of("по сети") : prefs.geoCity(),
                        new Runnable() {
                            @Override public void run() {
                                askKey("Город для погоды", "Пусто — определяется по сети",
                                        prefs.geoCity(), new KeySaver() {
                                            @Override public void save(final String city) {
                                                final SettingsActivity host = SettingsActivity.this;
                                                new Thread(new Runnable() {
                                                    @Override public void run() {
                                                        final boolean ok = Weather.setCity(host, city);
                                                        host.runOnUiThread(new Runnable() {
                                                            @Override public void run() {
                                                                Toast.makeText(host,
                                                                        ok ? T.of("Город сохранён")
                                                                                : T.of("Город не найден"),
                                                                        Toast.LENGTH_SHORT).show();
                                                                focusRow = T.of("Город");
                                                                rebuild();
                                                            }
                                                        });
                                                    }
                                                }).start();
                                            }
                                        }, "Город");
                            }
                        });
                group(T.of("Кеш"));
                choice(T.of("Описания обновлять"), new String[]{T.of("7 дней"), T.of("14 дней"), T.of("30 дней"), T.of("Никогда")},
                        ttlIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.metaTtlDays(i == 0 ? 7 : i == 1 ? 14 : i == 2 ? 30 : 0);
                            }
                        });
                row(T.of("Кеш картинок"), T.cacheSize(usedCacheMb(), prefs.imageCacheMb()),
                        new Runnable() {
                            @Override public void run() { askClearCache(); }
                        });
                break;

            case 4:
                final HideStore hiddenStore = new HideStore(this);
                if (hiddenStore.countAll() == 0) {
                    hint(T.of("Ничего не скрыто: всё, что нашли сервисы, показывается на полках"));
                } else {
                    hiddenGroup(hiddenStore, true, T.of("Скрытое из истории"),
                            T.of("Вернуть всё из истории"));
                    hiddenGroup(hiddenStore, false, T.of("Скрытое из избранного"),
                            T.of("Вернуть всё из избранного"));
                    hint(T.of("Скрытые позиции остаются в сервисе, но не показываются на полках"));
                }
                break;

            default:
                row(T.of("Версия"), versionName(), null);
                row(T.of("Продолжить просмотр"), countRows("content://android.media.tv/watch_next_program")
                        + " " + T.of("записей"), null);
                row(T.of("Избранное"), countRows("content://android.media.tv/preview_program")
                        + " " + T.of("записей"), null);
                row(T.of("Проверить обновления"), null, new Runnable() {
                    @Override public void run() {
                        Updater.check(SettingsActivity.this, new Updater.Callback() {
                            @Override public void onResult(final Updater.Release release, final String notes) {
                                if (release == null) {
                                    Toast.makeText(SettingsActivity.this, T.of("У вас последняя версия"),
                                            Toast.LENGTH_SHORT).show();
                                } else {
                                    UpdateUi.offer(SettingsActivity.this, release, notes);
                                }
                            }
                        });
                    }
                });
                toggle(T.of("Проверять при запуске"), prefs.checkUpdates(), new Setter() {
                    @Override public void set(boolean v) { prefs.checkUpdates(v); }
                });
                row(T.of("Сделать главным экраном"), null, new Runnable() {
                    @Override public void run() {
                        try {
                            startActivity(new Intent(android.provider.Settings.ACTION_HOME_SETTINGS));
                        } catch (Throwable e) {
                            Toast.makeText(SettingsActivity.this,
                                    T.of("Откройте «Настройки ТВ → Приложения → Главный экран»"),
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                });
                row(T.of("Сборка"), "github.com/korobcov/tvhistory", new Runnable() {
                    @Override public void run() {
                        try {
                            startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://github.com/korobcov/tvhistory")));
                        } catch (Exception ignored) {
                        }
                    }
                });
                hint(T.of("Приложение читает ряды Android TV и показывает постеры и описания из TMDB"));
                break;
        }
        hint(T.of("Назад — к списку настроек"));
        if (pendingShelfFocus != null) {
            View target = (pendingShelfFocusDown ? shelfDown : shelfUp).get(pendingShelfFocus);
            pendingShelfFocus = null;
            if (target != null) {
                final View focus = target;
                focus.post(new Runnable() {
                    @Override public void run() { focus.requestFocus(); }
                });
            }
        }
    }

    // — rows —

    /** One shelf in the list: its name, then ▲ ▼ and the Да/Нет switch under it. */
    /** The order screen: press OK on a shelf to pick it up, ▲▼ move it, OK puts it down. */
    private void buildOrderRows() {
        orderRows.clear();
        shelfBox = new LinearLayout(this);
        shelfBox.setOrientation(LinearLayout.VERTICAL);
        rows.addView(shelfBox);
        for (String[] shelf : orderedShelves()) orderRow(shelf[0], shelf[1]);
        hint(T.of("ОК — взять полку, ▲▼ — двигать, ОК — готово"));
    }

    private void orderRow(final String id, String label) {
        final LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setFocusable(true);
        line.setClickable(true);
        line.setPaddingRelative(dp(22), dp(13), dp(22), dp(13));
        line.setBackground(face(false));

        final TextView name = new TextView(this);
        name.setText(label);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        name.setTextColor(0xFFEDEDF0);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        line.addView(name);

        final TextView marks = new TextView(this);
        marks.setText("▲▼");
        marks.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        marks.setTextColor(Ui.accent(prefs));
        marks.setPadding(dp(10), 0, 0, 0);
        marks.setVisibility(View.GONE);
        line.addView(marks);

        line.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                boolean moving = id.equals(orderMovingId);
                line.setBackground(moving ? movingFace() : face(focused));
            }
        });
        line.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                orderMovingId = id.equals(orderMovingId) ? null : id;
                marks.setVisibility(id.equals(orderMovingId) ? View.VISIBLE : View.GONE);
                line.setBackground(id.equals(orderMovingId) ? movingFace() : face(true));
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        line.setLayoutParams(lp);
        (shelfBox != null ? shelfBox : rows).addView(line);
        rowViews.put(label, line);
        orderRows.put(id, line);
        if (firstRow == null) firstRow = line;
    }

    /** Swaps the picked-up shelf with its neighbour and keeps the focus on it. */
    private void moveOrderRow(String id, int delta) {
        java.util.List<String> order = currentOrder();
        int from = order.indexOf(id);
        int to = from + delta;
        if (from < 0 || to < 0 || to >= order.size()) return;
        java.util.Collections.swap(order, from, to);
        prefs.shelfOrder(order);
        prefs.shelfSort(Prefs.SORT_MANUAL);

        View line = orderRows.get(id);
        if (line == null || shelfBox == null) return;
        int childIndex = shelfBox.indexOfChild(line);
        if (childIndex < 0) return;
        shelfBox.removeView(line);
        int target = Math.max(0, Math.min(to, shelfBox.getChildCount()));
        shelfBox.addView(line, target);
        line.requestFocus();
    }

    private GradientDrawable movingFace() {
        GradientDrawable d = new GradientDrawable();
        d.setColor(0xFF3A3942);
        d.setStroke(dp(2), Ui.accent(prefs));
        return d;
    }

    /** One of the two hidden lists: a restore-all row first, then the titles themselves. */
    private void hiddenGroup(final HideStore store, final boolean fromContinue,
                             String title, String restoreAll) {
        int count = store.count(fromContinue);
        if (count == 0) return;
        group(title);
        row(restoreAll, String.valueOf(count), new Runnable() {
            @Override public void run() {
                store.clear(fromContinue);
                rebuild();
            }
        });
        for (final String key : store.hiddenKeys(fromContinue)) {
            row(store.label(key, fromContinue), T.of("вернуть"), new Runnable() {
                @Override public void run() {
                    store.unhide(key, fromContinue);
                    rebuild();
                }
            });
        }
    }

    /** Which apps sit on the launcher shelf, and in what order. */
    private void buildAppsRows() {
        final List<AppList.App> apps = AppList.launchers(this, true, prefs.appOrder(), prefs.appHidden());
        for (final AppList.App app : apps) {
            final boolean shown = !prefs.appHidden().contains(app.pkg);

            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setBackground(face(false));
            line.setPaddingRelative(dp(22), dp(10), dp(22), dp(10));

            TextView name = new TextView(this);
            name.setText(app.label);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            name.setTextColor(0xFFEDEDF0);
            name.setMaxLines(2);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            line.addView(name);

            final TextView up = chip("▲");
            final TextView down = chip("▼");
            up.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { moveApp(app.pkg, -1); }
            });
            down.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { moveApp(app.pkg, 1); }
            });
            line.addView(up);
            line.addView(down, chipParams(dp(6)));

            final Switch sw = new Switch(this);
            sw.setChecked(shown);
            sw.setFocusable(false);
            sw.setClickable(false);
            int accent = Ui.accent(prefs);
            sw.setThumbTintList(new ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{accent, 0xFF6B6B74}));
            sw.setTrackTintList(new ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{(accent & 0x00FFFFFF) | 0x66000000, 0xFF34333A}));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            slp.leftMargin = dp(10);
            sw.setLayoutParams(slp);
            line.addView(sw);

            line.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean next = !sw.isChecked();
                    sw.setChecked(next);
                    prefs.appHide(app.pkg, !next);
                }
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(6);
            line.setLayoutParams(lp);
            rows.addView(line);
        }
        hint(T.of("▲▼ — порядок, переключатель — показывать приложение на полке"));
    }

    private void moveApp(String pkg, int delta) {
        List<AppList.App> all = AppList.launchers(this, true, prefs.appOrder(), prefs.appHidden());
        List<String> order = new ArrayList<>();
        for (AppList.App app : all) order.add(app.pkg);
        int from = order.indexOf(pkg);
        int to = from + delta;
        if (from < 0 || to < 0 || to >= order.size()) return;
        java.util.Collections.swap(order, from, to);
        prefs.appOrder(order);
        rebuild();
    }

    /** A row with a real switch on the right: one press shows or hides the shelf. */
    private void switchRow(String label, boolean value, final Setter setter) {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setFocusable(true);
        line.setClickable(true);
        line.setPadding(dp(28), dp(11), dp(28), dp(11));
        line.setBackground(face(false));

        TextView name = new TextView(this);
        name.setText(label);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        name.setTextColor(0xFFEDEDF0);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        line.addView(name);

        final Switch sw = new Switch(this);
        sw.setChecked(value);
        sw.setFocusable(false);
        sw.setClickable(false);
        int accent = Ui.accent(prefs);
        int trackOn = (accent & 0x00FFFFFF) | 0x66000000;
        // On — the accent of the colour scheme, off — plainly grey, so the state reads at a glance.
        sw.setThumbTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{accent, 0xFF6B6B74}));
        sw.setTrackTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{trackOn, 0xFF34333A}));
        line.addView(sw);

        line.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean next = !sw.isChecked();
                sw.setChecked(next);
                setter.set(next);
            }
        });
        line.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
            }
        });

        rows.addView(line, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        if (firstRow == null) firstRow = line;
        rowViews.put(label, line);
    }

    /** The stored order, completed with every shelf the provider knows and the stored one lacks. */
    private java.util.List<String> currentOrder() {
        java.util.List<String> order = new java.util.ArrayList<>(prefs.shelfOrder());
        for (String[] shelf : MainActivity.shelfInventory(this)) {
            if (!order.contains(shelf[0])) order.add(shelf[0]);
        }
        return order;
    }

    /** Shelves in the order the main screen draws them, so the list matches what is on screen. */
    private java.util.List<String[]> orderedShelves() {
        java.util.List<String[]> inventory = new java.util.ArrayList<>();
        for (String[] shelf : MainActivity.shelfInventory(this)) inventory.add(shelf);
        final java.util.List<String> order = currentOrder();
        java.util.Collections.sort(inventory, new java.util.Comparator<String[]>() {
            @Override public int compare(String[] a, String[] b) {
                int ia = order.indexOf(a[0]), ib = order.indexOf(b[0]);
                if (ia < 0) ia = Integer.MAX_VALUE;
                if (ib < 0) ib = Integer.MAX_VALUE;
                return ia - ib;
            }
        });
        return inventory;
    }

    private TextView chip(String text) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        v.setGravity(Gravity.CENTER);
        v.setMinWidth(dp(38));
        v.setMinHeight(dp(40));
        v.setPadding(dp(8), dp(6), dp(8), dp(6));
        v.setTextColor(0xFFE6E1E6);
        v.setBackground(face(false));
        v.setFocusable(true);
        v.setClickable(true);
        v.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) { v.setBackground(face(focused)); }
        });
        return v;
    }

    private LinearLayout.LayoutParams chipParams(int leftMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = leftMargin;
        return lp;
    }

    /** Moves a shelf one step and switches the stored order to manual. */
    private void moveShelf(String id, int delta, boolean focusDown) {
        java.util.List<String> order = currentOrder();
        int from = order.indexOf(id);
        int to = from + delta;
        if (from < 0 || to < 0 || to >= order.size()) return;
        java.util.Collections.swap(order, from, to);
        prefs.shelfOrder(order);
        prefs.shelfSort(Prefs.SORT_MANUAL);

        // Swapped in place: a rebuild scrolled the whole section back to the top.
        LinearLayout line = rowView(id);
        if (line != null && shelfBox != null) {
            int childIndex = shelfBox.indexOfChild(line);
            if (childIndex >= 0) {
                shelfBox.removeView(line);
                int target = Math.max(0, Math.min(to, shelfBox.getChildCount()));
                shelfBox.addView(line, target);
            }
        }
        View arrow = (focusDown ? shelfDown : shelfUp).get(id);
        if (arrow != null) {
            final View focus = arrow;
            focus.post(new Runnable() {
                @Override public void run() { focus.requestFocus(); }
            });
        }
    }

    /** The row view a shelf's arrow belongs to. */
    private LinearLayout rowView(String id) {
        View up = shelfUp.get(id);
        if (up == null) return null;
        View controls = (View) up.getParent();
        return controls == null ? null : (LinearLayout) controls.getParent();
    }

    private void hint(String text) {
        TextView h = new TextView(this);
        h.setText(text);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        h.setTextColor(0xFF7C7C85);
        h.setPadding(dp(28), dp(12), dp(28), dp(4));
        h.setLineSpacing(dp(3), 1f);
        rows.addView(h);
    }

    /** A caption above a group of rows, the way the Lampa settings separate their blocks. */
    private void group(String text) {
        TextView g = new TextView(this);
        g.setText(text);
        g.setAllCaps(true);
        g.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        g.setTextColor(0xFF83838C);
        g.setLetterSpacing(0.06f);
        g.setPadding(dp(28), dp(20), dp(28), dp(6));
        rows.addView(g);
    }

    /** Every yes/no setting is a switch in the row itself; no extra page for "Да / Нет". */
    private void toggle(String label, final boolean value, final Setter setter) {
        switchRow(label, value, setter);
    }

    private void choice(final String label, final String[] options, final int current, final Picker picker) {
        row(label, options[current], new Runnable() {
            @Override public void run() {
                choiceLabel = label;
                choiceOptions = options;
                choiceCurrent = current;
                choicePicker = picker;
                level = 2;
                rebuild();
            }
        });
    }

    /** One value of the open picker: the name, and a tick on the one in use. */
    private void optionRow(final int index) {
        String text = choiceOptions[index];
        boolean checked = index == choiceCurrent;

        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setFocusable(true);
        line.setClickable(true);
        line.setPadding(dp(28), dp(15), dp(28), dp(15));
        line.setBackground(face(false));

        TextView name = new TextView(this);
        name.setText(text);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        name.setMaxLines(2);
        name.setTextColor(0xFFEDEDF0);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        line.addView(name);

        if (checked) {
            TextView tick = new TextView(this);
            tick.setText("✓");
            tick.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
            tick.setTextColor(0xFFEDEDF0);
            line.addView(tick);
        }

        line.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
            }
        });
        line.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                choicePicker.pick(index);
                level = 1;
                focusRow = choiceLabel;
                rebuild();
            }
        });
        line.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        rows.addView(line);
        optionViews.add(line);
        if (firstRow == null) firstRow = line;
    }

    private void row(String label, String value, final Runnable action) {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.VERTICAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setFocusable(true);
        line.setClickable(true);
        line.setPadding(dp(28), dp(13), dp(28), dp(13));
        line.setBackground(face(false));

        TextView name = new TextView(this);
        name.setText(label);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        name.setTextColor(0xFFEDEDF0);
        line.addView(name);

        TextView val = new TextView(this);
        if (value != null && !value.isEmpty()) {
            val.setText(value);
            val.setSingleLine(true);
            val.setEllipsize(android.text.TextUtils.TruncateAt.END);
            val.setPadding(0, dp(2), 0, 0);
            val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            val.setTextColor(0xFFB6B6BE);
            line.addView(val);
        }

        if (action != null) {
            line.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { action.run(); }
            });
        } else {
            line.setClickable(false);
            line.setFocusable(false);   // an informational row, not a control
        }
        line.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
                name.setTextColor(0xFFEDEDF0);
                val.setTextColor(0xFFB6B6BE);
            }
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = 0;
        line.setLayoutParams(lp);
        rows.addView(line);
        rowViews.put(label, line);
        if (firstRow == null) firstRow = line;
    }

    /** The list of options for a row, with the current value ticked. */
    private void showOptions(final String label, final String[] options, int current, final Picker picker) {
        final Dialog dialog = new Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(26), dp(22), dp(26), dp(20));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1B1B1F);
        bg.setCornerRadius(dp(14));
        box.setBackground(bg);

        TextView heading = new TextView(this);
        heading.setText(label);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        heading.setTextColor(0xFFF2F2F5);
        heading.setPadding(dp(6), 0, 0, dp(12));
        box.addView(heading);

        View currentView = null;
        for (int i = 0; i < options.length; i++) {
            final int index = i;
            final TextView option = new TextView(this);
            option.setText((i == current ? "✓  " : "     ") + options[i]);
            option.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
            option.setTextColor(0xFFE6E1E6);
            option.setPadding(dp(16), dp(13), dp(16), dp(13));
            option.setFocusable(true);
            option.setClickable(true);
            option.setBackground(face(false));
            option.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    v.setBackground(face(focused));
                    ((TextView) v).setTextColor(0xFFE6E1E6);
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
            dialog.getWindow().setLayout(dp(520), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
        if (currentView != null) currentView.requestFocus();
    }

    // — other dialogs —

    /** Own proxy for the API or for the pictures; empty turns it off. */
    private void askProxy(final boolean images) {
        final Dialog d = new Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(28), dp(22), dp(28), dp(22));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1B1B1F);
        bg.setCornerRadius(dp(14));
        box.setBackground(bg);

        TextView t = new TextView(this);
        t.setText(T.of(images ? "Свой прокси картинок" : "Свой прокси API"));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(0xFFF2F2F5);
        box.addView(t);

        TextView hint = new TextView(this);
        hint.setText(T.of(images
                ? "Например https://imagetmdb.com — адрес, к которому дописывается путь картинки"
                : "Например https://apitmdb.cub.red/3 — адрес, к которому дописывается путь запроса"));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hint.setTextColor(0xFF8C8C96);
        hint.setPadding(0, dp(6), 0, dp(12));
        box.addView(hint);

        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(images ? prefs.tmdbImageProxy() : prefs.tmdbApiProxy());
        input.setSelection(input.getText().length());
        input.setTextColor(0xFFE6E1E6);
        box.addView(input);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, dp(14), 0, 0);

        View save = dialogButton(T.of("Сохранить"));
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String value = Proxy.trimEnd(input.getText().toString());
                if (images) prefs.tmdbImageProxy(value); else prefs.tmdbApiProxy(value);
                d.dismiss();
                rebuild();
            }
        });
        buttons.addView(save);

        View cancel = dialogButton(T.of("Отмена"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(14);
        cancel.setLayoutParams(lp);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        buttons.addView(cancel);
        box.addView(buttons);

        d.setContentView(box);
        d.show();
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            d.getWindow().setGravity(Gravity.CENTER);
            d.getWindow().setLayout(dp(700), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        input.requestFocus();
    }

    private void askKey(final String heading, String hintText, String current, final KeySaver saver,
                        final String focusLabel) {
        final Dialog d = new Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(28), dp(22), dp(28), dp(22));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1B1B1F);
        bg.setCornerRadius(dp(14));
        box.setBackground(bg);

        TextView t = new TextView(this);
        t.setText(T.of(heading));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(0xFFF2F2F5);
        box.addView(t);

        TextView hint = new TextView(this);
        hint.setText(T.of(hintText));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hint.setTextColor(0xFF8C8C96);
        hint.setPadding(0, dp(6), 0, dp(12));
        box.addView(hint);

        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(current == null ? "" : current);
        input.setHint("0123456789abcdef0123456789abcdef");
        input.setTextColor(0xFFE8E8EA);
        input.setHintTextColor(0xFF6E6E78);
        box.addView(input);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, dp(16), 0, 0);

        View save = dialogButton(T.of("Сохранить"));
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                saver.save(input.getText().toString());
                d.dismiss();
                focusRow = T.of(focusLabel);
                rebuild();
            }
        });
        buttons.addView(save);

        View cancel = dialogButton(T.of("Отмена"));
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
            d.getWindow().setLayout(dp(720), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        d.show();
        input.requestFocus();
    }

    private void checkKey() {
        Toast.makeText(this, T.of("Проверяю…"), Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final boolean ok = Tmdb.checkKey(SettingsActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(SettingsActivity.this,
                                ok ? T.of("Ключ рабочий") : T.of("Ключ не принят TMDB"), Toast.LENGTH_LONG).show();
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
        t.setText(T.of("Очистить кеш картинок?"));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(0xFFF2F2F5);
        box.addView(t);

        TextView sub = new TextView(this);
        sub.setText(T.of("Постеры загрузятся заново при следующем запуске"));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        sub.setTextColor(0xFF9C9CA6);
        sub.setPadding(0, dp(8), 0, dp(16));
        box.addView(sub);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);

        View ok = dialogButton(T.of("Очистить"));
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                clearImageCache();
                d.dismiss();
                focusRow = T.of("Кеш картинок");
                rebuild();
            }
        });
        buttons.addView(ok);

        View cancel = dialogButton(T.of("Отмена"));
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
            d.getWindow().setLayout(dp(640), LinearLayout.LayoutParams.WRAP_CONTENT);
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
        b.setTextColor(0xFFE6E1E6);
        b.setBackground(face(false));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                b.setBackground(face(focused));
                b.setTextColor(0xFFE6E1E6);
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

    /** Rows the TV provider holds right now: proof that nothing is dropped silently. */
    private int countRows(String uri) {
        android.database.Cursor c = null;
        try {
            c = getContentResolver().query(android.net.Uri.parse(uri),
                    new String[]{"package_name"}, null, null, null);
            return c == null ? -1 : c.getCount();
        } catch (Exception e) {
            return -1;
        } finally {
            if (c != null) c.close();
        }
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    private long usedCacheMb() {
        File dir = new File(getCacheDir(), "img");
        File[] files = dir.listFiles();
        long total = 0;
        if (files != null) for (File f : files) total += f.length();
        return total / (1024 * 1024);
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

    /** "api.themoviedb.org" reads better than the whole URL. */
    private String sourceName(String base) {
        if (base == null || base.isEmpty()) base = "https://api.themoviedb.org/3";
        try {
            return android.net.Uri.parse(base).getHost();
        } catch (Exception e) {
            return base;
        }
    }

    private int proxyIndex() {
        String mode = prefs.tmdbProxy();
        return Proxy.MODE_ON.equals(mode) ? 1 : Proxy.MODE_OFF.equals(mode) ? 2 : 0;
    }

    private int uiLangIndex() {
        String v = prefs.uiLang();
        return Prefs.LANG_RU.equals(v) ? 1
                : Prefs.LANG_EN.equals(v) ? 2
                : Prefs.LANG_AR.equals(v) ? 3 : 0;
    }

    private int langIndex() {
        String v = prefs.langSetting();
        return Prefs.LANG_RU.equals(v) ? 1
                : Prefs.LANG_EN.equals(v) ? 2
                : Prefs.LANG_AR.equals(v) ? 3 : 0;
    }

    private int ttlIndex() {
        int d = prefs.metaTtlDays();
        return d == 7 ? 0 : d == 14 ? 1 : d == 30 ? 2 : 3;
    }

    /** Material dark roles: text stays light, the focus is a tinted surface with an accent outline. */
    /** A plain band, no frame: the focused row is simply lighter than the panel. */
    private GradientDrawable face(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(focused ? 0xFF2F2E34 : 0x00000000);
        return d;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    interface Setter { void set(boolean value); }

    interface KeySaver { void save(String key); }

    interface Picker { void pick(int index); }
}
