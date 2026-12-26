package com.nsof.tvhistory;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Launcher settings in a unified frosted-glass drawer on the right.
 * Top level lists the 5 launcher sections with short summaries; each drills into uniform rows,
 * and Back steps up one level at a time.
 */
public class SettingsActivity extends Activity {

    private static final int PANEL_DP = 396;
    private static final int REQ_WALLPAPER = 41;
    private static final int REQ_HOME_ROLE = 42;

    private static final String LANG_RU = "Русский";
    private static final String LANG_EN = "English";
    private static final String LANG_AR = "العربية";

    private Prefs prefs;
    private LinearLayout rows;
    private ScrollView scroller;
    private TextView title;
    private View panel;

    /** 0 = sections, 1 = section rows, 2 = option picker, 4 = app visibility, 5 = app order. */
    private int level;
    private int section;
    private String focusRow;
    private int focusSectionItem = -1;
    private View firstRow;

    private String choiceLabel;
    private String[] choiceOptions;
    private int choiceCurrent;
    private Picker choicePicker;
    private final List<View> optionViews = new ArrayList<>();

    private String appMovingPkg;
    private final Map<String, View> appOrderRows = new HashMap<>();
    private final Map<String, View> appOrderMarks = new HashMap<>();
    private LinearLayout appOrderBox;

    private final Map<String, View> rowViews = new HashMap<>();
    private boolean refreshOnResume;
    private volatile boolean plexCancelled;

    private String[] sections() {
        return new String[]{
                T.of("Главный экран"),
                T.of("Поиск"),
                T.of("Приложения и полки"),
                T.of("Метаданные и сеть"),
                T.of("Система")
        };
    }

    private String[] sectionSubtitles() {
        return new String[]{
                T.of("Фон, шапка, тема, постеры"),
                T.of("Область поиска, «Где смотреть», Plex"),
                T.of("Порядок приложений, история, избранное"),
                T.of("TMDB, рейтинги, прокси, кеш"),
                T.of("Главный экран ТВ, обновления, о приложении")
        };
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        T.init(prefs);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setColor(0xF2161A22);
        GradientDrawable edgeLine = new GradientDrawable();
        edgeLine.setColor(0x26FFFFFF);
        LayerDrawable panelDrawable = new LayerDrawable(new Drawable[]{panelBg, edgeLine});
        panelDrawable.setLayerGravity(1, Gravity.START);
        panelDrawable.setLayerWidth(1, dp(1));
        box.setBackground(panelDrawable);
        box.setElevation(dp(16));
        box.setPadding(0, dp(26), 0, 0);

        title = new TextView(this);
        title.setText(T.of("Настройки"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        title.setTextColor(0xFFF2F2F5);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setPadding(dp(28), 0, dp(28), dp(14));
        box.addView(title);

        View titleDivider = new View(this);
        titleDivider.setBackgroundColor(0x1FFFFFFF);
        box.addView(titleDivider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));

        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(0, dp(6), 0, dp(36));
        scroller = new ScrollView(this);
        scroller.setFocusable(false);
        scroller.setVerticalScrollBarEnabled(false);
        scroller.addView(rows, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        box.addView(scroller, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        panel = box;

        android.widget.FrameLayout host = new android.widget.FrameLayout(this);
        host.setBackgroundColor(0x66000000);
        host.setFocusable(false);
        host.addView(box, new android.widget.FrameLayout.LayoutParams(
                dp(PANEL_DP), android.widget.FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END));
        setContentView(host);

        android.view.Window w = getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT);
        }
        box.setTranslationX(dp(PANEL_DP));
        box.post(new Runnable() {
            @Override public void run() {
                box.setTranslationX(dp(PANEL_DP));
                box.animate().translationX(0f).setDuration(220).start();
            }
        });
        rebuild();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (level == 5 && appMovingPkg != null && e.getAction() == KeyEvent.ACTION_DOWN) {
            int code = e.getKeyCode();
            if (code == KeyEvent.KEYCODE_DPAD_UP) {
                moveAppOrderRow(appMovingPkg, -1);
                return true;
            }
            if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
                moveAppOrderRow(appMovingPkg, 1);
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }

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

    @Override protected void onDestroy() {
        plexCancelled = true;
        super.onDestroy();
    }

    @Override protected void onResume() {
        super.onResume();
        if (refreshOnResume) {
            refreshOnResume = false;
            focusRow = T.of("Сделать главным экраном");
            rebuild();
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == REQ_HOME_ROLE) {
            focusRow = T.of("Сделать главным экраном");
            rebuild();
            return;
        }
        if (request != REQ_WALLPAPER || result != RESULT_OK || data == null || data.getData() == null) return;
        try {
            boolean ok = Wallpaper.save(this, getContentResolver().openInputStream(data.getData()));
            if (ok) prefs.bumpWallpaperVersion();
            Toast.makeText(this, ok ? T.of("Обои сохранены") : T.of("Не удалось сохранить"),
                    Toast.LENGTH_SHORT).show();
            focusRow = T.of("Фон экрана");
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
        if (level == 5) {
            if (appMovingPkg != null) {
                View line = appOrderRows.get(appMovingPkg);
                View marks = appOrderMarks.get(appMovingPkg);
                appMovingPkg = null;
                if (marks != null) marks.setVisibility(View.GONE);
                if (line != null) line.setBackground(face(line.isFocused()));
                return;
            }
            level = 1;
            focusRow = T.of("Порядок приложений");
            rebuild();
            return;
        }
        if (level == 6) {
            level = 1;
            focusRow = T.of("Поля погоды");
            rebuild();
            return;
        }
        if (level == 8) {
            level = 1;
            focusRow = T.of("Приложения в поиске");
            rebuild();
            return;
        }
        if (level == 4) {
            level = 1;
            focusRow = T.of("Приложения на полке");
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
        v.animate().translationX(dp(PANEL_DP))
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
        Ui.rtl(panel);
        String[] secs = sections();
        String[] subs = sectionSubtitles();

        if (level == 0) {
            title.setText(T.of("Настройки"));
            for (int i = 0; i < secs.length; i++) sectionRow(i, secs[i], subs[i]);
        } else if (level == 2) {
            title.setText(choiceLabel != null ? choiceLabel : T.of("Выбрать"));
            for (int i = 0; i < choiceOptions.length; i++) optionRow(i);
        } else if (level == 4) {
            title.setText(T.of("Приложения на полке"));
            buildAppsRows();
        } else if (level == 5) {
            title.setText(T.of("Порядок приложений"));
            buildAppOrderRows();
        } else if (level == 6) {
            title.setText(T.of("Поля погоды"));
            buildWeatherFieldsRows();
        } else if (level == 8) {
            title.setText(T.of("Приложения в поиске"));
            buildBlockedAppsRows();
        } else {
            title.setText(secs[section]);
            buildSectionRows();
        }

        View target = null;
        if (focusRow != null) target = rowViews.get(focusRow);
        focusRow = null;
        if (target == null && level == 0 && focusSectionItem >= 0 && focusSectionItem < secs.length) {
            target = rowViews.get(secs[focusSectionItem]);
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

    private void sectionRow(final int index, String label, String summary) {
        drillRow(label, summary, new Runnable() {
            @Override public void run() {
                section = index;
                level = 1;
                rebuild();
            }
        });
    }

    private void buildSectionRows() {
        switch (section) {
            case 0:
                group(T.of("Фон"));
                choice(T.of("Фон экрана"),
                        new String[]{
                                T.of("Фото дня (Bing)"), T.of("Кадры из кино"),
                                T.of("Природа"), T.of("Космос"),
                                T.of("Ночной город"), T.of("Горы"),
                                T.of("Океан"), T.of("Минимализм"),
                                T.of("Своя картинка"), T.of("Нет (тёмный)")
                        },
                        defaultBgThemeIndex(), new Picker() {
                            @Override public void pick(int i) {
                                if (i == 8) {
                                    pickWallpaper();
                                    return;
                                }
                                String[] keys = {
                                        Prefs.BG_BING, Prefs.BG_CINEMA,
                                        Prefs.BG_NATURE, Prefs.BG_SPACE,
                                        Prefs.BG_CITY, Prefs.BG_MOUNTAINS,
                                        Prefs.BG_OCEAN, Prefs.BG_MINIMAL,
                                        Prefs.BG_BING, Prefs.BG_NONE
                                };
                                Wallpaper.clear(SettingsActivity.this);
                                prefs.defaultBgTheme(keys[Math.max(0, Math.min(i, keys.length - 1))]);
                                prefs.defaultBgForceRefresh(true);
                            }
                        });
                if (!Wallpaper.has(this) && !Prefs.BG_NONE.equals(prefs.defaultBgTheme())) {
                    row(T.of("Обновить фон"), T.of("новая картинка"), new Runnable() {
                        @Override public void run() {
                            final SettingsActivity host = SettingsActivity.this;
                            Toast.makeText(host, T.of("Загрузка…"), Toast.LENGTH_SHORT).show();
                            Io.net(new Runnable() {
                                @Override public void run() {
                                    final boolean ok = Wallpaper.refreshOnlineSync(host);
                                    host.runOnUiThread(new Runnable() {
                                        @Override public void run() {
                                            if (ok) prefs.bumpWallpaperVersion();
                                            Toast.makeText(host,
                                                    ok ? T.of("Фон обновлён") : T.of("Не удалось загрузить фон"),
                                                    Toast.LENGTH_SHORT).show();
                                        }
                                    });
                                }
                            });
                        }
                    });
                }
                String appRowMode = prefs.appRowBackdropMode();
                int appRowIdx = Prefs.APP_ROW_BG_FIRST.equals(appRowMode) ? 1
                        : Prefs.APP_ROW_BG_RANDOM.equals(appRowMode) ? 2 : 0;
                choice(T.of("Фон полки приложений"),
                        new String[]{
                                T.of("Стандартный фон"),
                                T.of("Кадр первого фильма"),
                                T.of("Случайный кадр приложения")
                        },
                        appRowIdx, new Picker() {
                            @Override public void pick(int i) {
                                String mode = i == 1 ? Prefs.APP_ROW_BG_FIRST
                                        : i == 2 ? Prefs.APP_ROW_BG_RANDOM
                                        : Prefs.APP_ROW_BG_DEFAULT;
                                prefs.appRowBackdropMode(mode);
                            }
                        });
                switchRow(T.of("Фоновый кадр фильма"), prefs.showBackdrop(), new Setter() {
                    @Override public void set(boolean v) { prefs.showBackdrop(v); }
                });
                choice(T.of("Затемнение фона"),
                        new String[]{T.of("Слабое"), T.of("Среднее"), T.of("Сильное")},
                        dimIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.backdropDim(i == 0 ? Prefs.DIM_LOW
                                        : i == 2 ? Prefs.DIM_HIGH : Prefs.DIM_MEDIUM);
                            }
                        });

                group(T.of("Шапка и погода"));
                switchRow(T.of("Погода в шапке"), prefs.showWeather(), new Setter() {
                    @Override public void set(boolean v) { prefs.showWeather(v); }
                });
                drillRow(T.of("Поля погоды"), weatherFieldsSummary(), new Runnable() {
                    @Override public void run() {
                        level = 6;
                        rebuild();
                    }
                });
                row(T.of("Город"), citySummary(),
                        new Runnable() {
                            @Override public void run() {
                                askKey(T.of("Город для погоды"), T.of("Пусто — определяется по сети"),
                                        prefs.geoManual() ? prefs.geoCity() : "", T.of("Москва"), new KeySaver() {
                                            @Override public void save(final String city) {
                                                final SettingsActivity host = SettingsActivity.this;
                                                Io.net(new Runnable() {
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
                                                });
                                            }
                                        }, T.of("Город"));
                            }
                        });
                choice(T.of("Источник погоды"),
                        new String[]{T.of("Авто"), T.of("Яндекс Погода"),
                                "Yr.no (MET Norway)", "Open-Meteo", "wttr.in"},
                        weatherProviderIndex(), new Picker() {
                            @Override public void pick(int i) {
                                String[] codes = {Prefs.WEATHER_AUTO, Prefs.WEATHER_YANDEX,
                                        Prefs.WEATHER_MET_NO, Prefs.WEATHER_OPEN_METEO, Prefs.WEATHER_WTTR};
                                prefs.weatherProvider(codes[Math.max(0, Math.min(i, codes.length - 1))]);
                                Weather.invalidate(SettingsActivity.this);
                            }
                        });
                if (Prefs.WEATHER_YANDEX.equals(prefs.weatherProvider())
                        || Prefs.WEATHER_AUTO.equals(prefs.weatherProvider())) {
                    row(T.of("Ключ Яндекс Погоды"),
                            prefs.yandexWeatherKey().isEmpty() ? T.of("не задан") : T.of("задан"),
                            new Runnable() {
                                @Override public void run() {
                                    askKey(T.of("Ключ API Яндекс Погоды"),
                                            T.of("Для точной погоды в РФ (X-Yandex-Weather-Key). Без ключа работает Yr.no / Open-Meteo"),
                                            prefs.yandexWeatherKey(),
                                            "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx",
                                            new KeySaver() {
                                                @Override public void save(String key) {
                                                    prefs.yandexWeatherKey(key);
                                                    Weather.invalidate(SettingsActivity.this);
                                                }
                                            }, T.of("Ключ Яндекс Погоды"));
                                }
                            });
                }
                choice(T.of("Кнопка «ТВ и входы»"),
                        new String[]{T.of("Авто"), T.of("Всегда"), T.of("Скрыть")},
                        tvInputsIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.tvInputsMode(i == 1 ? Prefs.TV_INPUTS_SHOW
                                        : i == 2 ? Prefs.TV_INPUTS_HIDE : Prefs.TV_INPUTS_AUTO);
                            }
                        });

                group(T.of("Интерфейс"));
                choice(T.of("Язык интерфейса"),
                        new String[]{T.of("Как в системе"), LANG_RU, LANG_EN, LANG_AR},
                        uiLangIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.uiLang(i == 1 ? Prefs.LANG_RU
                                        : i == 2 ? Prefs.LANG_EN
                                        : i == 3 ? Prefs.LANG_AR : Prefs.LANG_SYSTEM);
                                T.init(prefs);
                                Weather.invalidate(SettingsActivity.this);
                            }
                        });
                choice(T.of("Цветовая схема"), Ui.names(), Ui.indexOf(prefs.theme()), new Picker() {
                    @Override public void pick(int i) { prefs.theme(Ui.THEMES[i].id); }
                });
                choice(T.of("Размер постеров"),
                        new String[]{T.of("Маленькие"), T.of("Средние"), T.of("Большие")},
                        sizeIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.posterSize(i == 0 ? Prefs.SMALL : i == 2 ? Prefs.LARGE : Prefs.MEDIUM);
                            }
                        });
                switchRow(T.of("Панель описания справа"), prefs.showDetailsPanel(), new Setter() {
                    @Override public void set(boolean v) { prefs.showDetailsPanel(v); }
                });
                switchRow(T.of("Жанры в панели описания"), prefs.showPanelGenres(), new Setter() {
                    @Override public void set(boolean v) { prefs.showPanelGenres(v); }
                });
                switchRow(T.of("Жанры на странице фильма"), prefs.showDetailGenres(), new Setter() {
                    @Override public void set(boolean v) { prefs.showDetailGenres(v); }
                });
                switchRow(T.of("Сезон и серия на карточке"), prefs.showEpisode(), new Setter() {
                    @Override public void set(boolean v) { prefs.showEpisode(v); }
                });
                break;

            case 1:
                switchRow(T.of("Кнопка «Поиск» в шапке"), prefs.showSearch(), new Setter() {
                    @Override public void set(boolean v) { prefs.showSearch(v); }
                });
                choice(T.of("Область поиска"),
                        new String[]{
                                T.of("Только локальный"), T.of("Локальный + глобальный"),
                                T.of("Только глобальный")
                        },
                        scopeIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.searchScope(i == 0 ? Prefs.SCOPE_LOCAL
                                        : i == 2 ? Prefs.SCOPE_GLOBAL : Prefs.SCOPE_BOTH);
                            }
                        });
                choice(T.of("Фон поиска"),
                        new String[]{T.of("Тёмный"), T.of("Как на главном")},
                        searchBgIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.searchBackground(i == 0 ? Prefs.SEARCH_BG_BLACK : Prefs.SEARCH_BG_WALLPAPER);
                            }
                        });
                switchRow(T.of("Добавлять год в поиск"), prefs.searchYear(), new Setter() {
                    @Override public void set(boolean v) { prefs.searchYear(v); }
                });
                final String plex = prefs.plexToken();
                row(T.of("Plex"),
                        plex == null || plex.trim().isEmpty() ? T.of("не подключён") : T.of("подключён"),
                        new Runnable() {
                            @Override public void run() { askPlexLogin(); }
                        });
                drillRow(T.of("Приложения в поиске"), null, new Runnable() {
                    @Override public void run() {
                        level = 8;
                        rebuild();
                    }
                });
                break;

            case 2:
                group(T.of("Полка приложений"));
                choice(T.of("Сортировка приложений"),
                        new String[]{
                                T.of("По имени"),
                                T.of("По частоте запуска"),
                                T.of("Вручную")
                        },
                        appSortIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.appSort(i == 1 ? Prefs.SORT_COUNT
                                        : i == 2 ? Prefs.SORT_MANUAL : Prefs.SORT_NAME);
                            }
                        });
                drillRow(T.of("Порядок приложений"), null, new Runnable() {
                    @Override public void run() {
                        level = 5;
                        rebuild();
                    }
                });
                drillRow(T.of("Приложения на полке"), null, new Runnable() {
                    @Override public void run() {
                        level = 4;
                        rebuild();
                    }
                });

                group(T.of("Полки контента"));
                switchRow(T.of("«Продолжить просмотр»"), prefs.showContinue(), new Setter() {
                    @Override public void set(boolean v) { prefs.showContinue(v); }
                });
                switchRow(T.of("«Избранное»"), prefs.showFavourites(), new Setter() {
                    @Override public void set(boolean v) { prefs.showFavourites(v); }
                });
                choice(T.of("Сначала показывать"),
                        new String[]{T.of("Продолжить просмотр"), T.of("Избранное")},
                        prefs.continueFirst() ? 0 : 1, new Picker() {
                            @Override public void pick(int i) { prefs.continueFirst(i == 0); }
                        });
                choice(T.of("Сортировка карточек"),
                        new String[]{T.of("По свежести"), T.of("По названию")},
                        Prefs.SORT_NAME.equals(prefs.itemSort()) ? 1 : 0, new Picker() {
                            @Override public void pick(int i) {
                                prefs.itemSort(i == 1 ? Prefs.SORT_NAME : Prefs.SORT_RECENT);
                            }
                        });
                switchRow(T.of("Прятать рекламу Кинопоиска"), prefs.hideKinopoiskAds(), new Setter() {
                    @Override public void set(boolean v) { prefs.hideKinopoiskAds(v); }
                });
                break;

            case 3:
                group(T.of("TMDB и прокси"));
                choice(T.of("Язык данных TMDB"),
                        new String[]{T.of("Как в системе"), LANG_RU, LANG_EN, LANG_AR},
                        langIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.langSetting(i == 1 ? Prefs.LANG_RU
                                        : i == 2 ? Prefs.LANG_EN
                                        : i == 3 ? Prefs.LANG_AR : Prefs.LANG_SYSTEM);
                            }
                        });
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
                row(T.of("Ключ TMDB"), prefs.hasOwnKey() ? T.of("свой") : T.of("встроенный"), new Runnable() {
                    @Override public void run() {
                        askKey("Ключ TMDB API", "Пусто — используется встроенный из сборки",
                                prefs.hasOwnKey() ? prefs.sp.getString("tmdb_key", "") : "",
                                "0123456789abcdef0123456789abcdef",
                                new KeySaver() {
                                    @Override public void save(String key) { prefs.tmdbKey(key); }
                                }, "Ключ TMDB");
                    }
                });
                row(T.of("Ключ OMDb"), prefs.omdbKey().isEmpty() ? T.of("нет") : T.of("свой"),
                        new Runnable() {
                            @Override public void run() {
                                askKey("Ключ OMDb API", "Пусто — рейтинги IMDb и Rotten Tomatoes не показываются",
                                        prefs.omdbKey(), "0123456789abcdef0123456789abcdef",
                                        new KeySaver() {
                                            @Override public void save(String key) { prefs.omdbKey(key); }
                                        }, "Ключ OMDb");
                            }
                        });
                if (prefs.hasOwnKey()) {
                    row(T.of("Проверить ключ"), T.of("запрос"), new Runnable() {
                        @Override public void run() { checkKey(); }
                    });
                }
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

                group(T.of("Рейтинги"));
                switchRow("TMDB", prefs.showTmdb(), new Setter() {
                    @Override public void set(boolean v) { prefs.showTmdb(v); }
                });
                switchRow("IMDb", prefs.showImdb(), new Setter() {
                    @Override public void set(boolean v) { prefs.showImdb(v); }
                });
                switchRow("Rotten Tomatoes", prefs.showRt(), new Setter() {
                    @Override public void set(boolean v) { prefs.showRt(v); }
                });
                switchRow("Metacritic", prefs.showMeta(), new Setter() {
                    @Override public void set(boolean v) { prefs.showMeta(v); }
                });

                group(T.of("Кеш"));
                choice(T.of("Описания обновлять"),
                        new String[]{T.of("7 дней"), T.of("14 дней"), T.of("30 дней"), T.of("Никогда")},
                        ttlIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.metaTtlDays(i == 0 ? 7 : i == 1 ? 14 : i == 2 ? 30 : 0);
                            }
                        });
                row(T.of("Кеш картинок"),
                        T.cacheSizeBytes(DiskCache.imagesBytes(this), prefs.imageCacheMb()),
                        new Runnable() {
                            @Override public void run() { askClearCache(); }
                        });
                choice(T.of("Лимит кеша картинок"),
                        new String[]{"128 " + T.of("МБ"), "256 " + T.of("МБ"),
                                "512 " + T.of("МБ"), "1024 " + T.of("МБ")},
                        cacheLimitIndex(), new Picker() {
                            @Override public void pick(int i) {
                                int[] limits = {128, 256, 512, 1024};
                                prefs.imageCacheMb(limits[Math.max(0, Math.min(i, limits.length - 1))]);
                            }
                        });
                row(T.of("Кеш описаний"),
                        T.metaCacheSize(DiskCache.metaBytes(this), DiskCache.metaCount(this)),
                        new Runnable() {
                            @Override public void run() { askClearMetaCache(); }
                        });
                break;

            default:
                row(T.of("Сделать главным экраном"), homeStatus(), new Runnable() {
                    @Override public void run() { openHomeChooser(); }
                });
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
                switchRow(T.of("Проверять при запуске"), prefs.checkUpdates(), new Setter() {
                    @Override public void set(boolean v) { prefs.checkUpdates(v); }
                });

                group(T.of("О приложении"));
                row(T.of("Версия"), versionName(), null);
                row(T.of("Продолжить просмотр"), countRows("content://android.media.tv/watch_next_program")
                        + " " + T.of("записей"), null);
                row(T.of("Избранное"), countRows("content://android.media.tv/preview_program")
                        + " " + T.of("записей"), null);
                row(T.of("GitHub"), "github.com/korobcov/lura", new Runnable() {
                    @Override public void run() {
                        try {
                            startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://github.com/korobcov/lura")));
                        } catch (Exception ignored) {
                        }
                    }
                });
                break;
        }
    }

    // — sub-screens —

    private void buildAppsRows() {
        final List<AppList.App> apps = AppList.launchers(this, true, prefs.appOrder(), prefs.appHidden());
        for (final AppList.App app : apps) {
            final boolean shown = !prefs.appHidden().contains(app.pkg);

            final LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setFocusable(true);
            line.setClickable(true);
            line.setBackground(face(false));
            line.setPaddingRelative(dp(28), dp(11), dp(28), dp(11));

            if (app.icon != null) {
                ImageView icon = new ImageView(this);
                icon.setImageDrawable(app.icon);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(26), dp(26));
                ilp.setMarginEnd(dp(12));
                line.addView(icon, ilp);
            }

            TextView name = new TextView(this);
            name.setText(app.label);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
            name.setTextColor(0xFFEDEDF0);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            line.addView(name);

            final Switch sw = styledSwitch(shown);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            slp.setMarginStart(dp(10));
            sw.setLayoutParams(slp);
            line.addView(sw);

            line.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    line.setBackground(face(focused));
                }
            });
            line.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean next = !sw.isChecked();
                    sw.setChecked(next);
                    prefs.appHide(app.pkg, !next);
                }
            });

            rows.addView(line, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            rowViews.put(app.pkg, line);
            if (firstRow == null) firstRow = line;
        }
    }

    private void buildAppOrderRows() {
        appOrderRows.clear();
        appOrderMarks.clear();
        appOrderBox = new LinearLayout(this);
        appOrderBox.setOrientation(LinearLayout.VERTICAL);
        rows.addView(appOrderBox);
        final List<AppList.App> apps = AppList.launchers(this, true, prefs.appOrder(), prefs.appHidden());
        for (final AppList.App app : apps) {
            final String pkg = app.pkg;
            final LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setFocusable(true);
            line.setClickable(true);
            line.setPaddingRelative(dp(28), dp(12), dp(28), dp(12));
            line.setBackground(face(false));

            if (app.icon != null) {
                ImageView icon = new ImageView(this);
                icon.setImageDrawable(app.icon);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(26), dp(26));
                ilp.setMarginEnd(dp(12));
                line.addView(icon, ilp);
            }

            TextView name = new TextView(this);
            name.setText(app.label);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
            name.setTextColor(0xFFEDEDF0);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            line.addView(name);

            final TextView marks = new TextView(this);
            marks.setText("▲▼");
            marks.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            marks.setTextColor(Ui.accent(prefs));
            marks.setPadding(dp(10), 0, 0, 0);
            marks.setVisibility(pkg.equals(appMovingPkg) ? View.VISIBLE : View.GONE);
            line.addView(marks);
            appOrderMarks.put(pkg, marks);

            line.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    boolean moving = pkg.equals(appMovingPkg);
                    line.setBackground(moving ? movingFace() : face(focused));
                }
            });
            line.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (appMovingPkg != null && !pkg.equals(appMovingPkg)) {
                        View prevLine = appOrderRows.get(appMovingPkg);
                        View prevMarks = appOrderMarks.get(appMovingPkg);
                        if (prevMarks != null) prevMarks.setVisibility(View.GONE);
                        if (prevLine != null) prevLine.setBackground(face(false));
                    }
                    appMovingPkg = pkg.equals(appMovingPkg) ? null : pkg;
                    marks.setVisibility(pkg.equals(appMovingPkg) ? View.VISIBLE : View.GONE);
                    line.setBackground(pkg.equals(appMovingPkg) ? movingFace() : face(true));
                }
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(2);
            line.setLayoutParams(lp);
            appOrderBox.addView(line);
            appOrderRows.put(pkg, line);
            if (firstRow == null) firstRow = line;
        }
    }

    private void moveAppOrderRow(String pkg, int delta) {
        List<AppList.App> all = AppList.launchers(this, true, prefs.appOrder(), prefs.appHidden());
        List<String> order = new ArrayList<>();
        for (AppList.App app : all) order.add(app.pkg);
        int from = order.indexOf(pkg);
        int to = from + delta;
        if (from < 0 || to < 0 || to >= order.size()) return;
        java.util.Collections.swap(order, from, to);
        prefs.appOrder(order);

        View line = appOrderRows.get(pkg);
        if (line == null || appOrderBox == null) return;
        int childIndex = appOrderBox.indexOfChild(line);
        if (childIndex < 0) return;
        appOrderBox.removeView(line);
        int target = Math.max(0, Math.min(to, appOrderBox.getChildCount()));
        appOrderBox.addView(line, target);
        line.requestFocus();
    }

    // — row builders —

    private void switchRow(String label, boolean value, final Setter setter) {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setFocusable(true);
        line.setClickable(true);
        line.setPaddingRelative(dp(28), dp(11), dp(28), dp(11));
        line.setBackground(face(false));

        final TextView name = new TextView(this);
        name.setText(label);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
        name.setTextColor(0xFFEDEDF0);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        line.addView(name);

        final Switch sw = styledSwitch(value);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.setMarginStart(dp(10));
        sw.setLayoutParams(slp);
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
                name.setTextColor(focused ? 0xFFFFFFFF : 0xFFEDEDF0);
            }
        });

        rows.addView(line, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        if (firstRow == null) firstRow = line;
        rowViews.put(label, line);
    }

    private Switch styledSwitch(boolean checked) {
        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setFocusable(false);
        sw.setClickable(false);
        int accent = Ui.accent(prefs);
        int trackOn = (accent & 0x00FFFFFF) | 0x66000000;
        sw.setThumbTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{accent, 0xFF6B6B74}));
        sw.setTrackTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{trackOn, 0xFF34333A}));
        return sw;
    }

    private void choice(final String label, final String[] options, final int current, final Picker picker) {
        final int safe = Math.max(0, Math.min(current, options.length - 1));
        drillRow(label, options[safe], new Runnable() {
            @Override public void run() {
                choiceLabel = label;
                choiceOptions = options;
                choiceCurrent = safe;
                choicePicker = picker;
                level = 2;
                rebuild();
            }
        });
    }

    private void optionRow(final int index) {
        String text = choiceOptions[index];
        boolean checked = index == choiceCurrent;

        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setFocusable(true);
        line.setClickable(true);
        line.setPaddingRelative(dp(28), dp(14), dp(28), dp(14));
        line.setBackground(face(false));

        TextView name = new TextView(this);
        name.setText(text);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
        name.setTextColor(checked ? 0xFFFFFFFF : 0xFFEDEDF0);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        line.addView(name);

        if (checked) {
            TextView tick = new TextView(this);
            tick.setText("✓");
            tick.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
            tick.setTextColor(Ui.accent(prefs));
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

    private void drillRow(String label, String value, Runnable action) {
        rowInternal(label, value, action, true);
    }

    private void row(String label, String value, final Runnable action) {
        rowInternal(label, value, action, false);
    }

    private void rowInternal(String label, String value, final Runnable action, boolean chevron) {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.HORIZONTAL);
        outer.setGravity(Gravity.CENTER_VERTICAL);
        outer.setFocusable(action != null);
        outer.setClickable(action != null);
        outer.setPaddingRelative(dp(28), dp(12), dp(28), dp(12));
        outer.setBackground(face(false));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        final TextView name = new TextView(this);
        name.setText(label);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
        name.setTextColor(action != null ? 0xFFEDEDF0 : 0xFFAAB2BE);
        textCol.addView(name);

        final TextView val = new TextView(this);
        if (value != null && !value.isEmpty()) {
            val.setText(value);
            val.setSingleLine(true);
            val.setEllipsize(android.text.TextUtils.TruncateAt.END);
            val.setPadding(0, dp(2), 0, 0);
            val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            val.setTextColor(0xFF8F98A6);
            textCol.addView(val);
        }
        outer.addView(textCol);

        final TextView arrow;
        if (chevron) {
            arrow = new TextView(this);
            arrow.setText(T.isArabic() ? "‹" : "›");
            arrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
            arrow.setTextColor(0xFF7C8594);
            arrow.setPaddingRelative(dp(12), 0, 0, 0);
            outer.addView(arrow);
        } else {
            arrow = null;
        }

        if (action != null) {
            outer.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { action.run(); }
            });
            outer.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    v.setBackground(face(focused));
                    name.setTextColor(focused ? 0xFFFFFFFF : 0xFFEDEDF0);
                    val.setTextColor(focused ? 0xFFCBD5E1 : 0xFF8F98A6);
                    if (arrow != null) arrow.setTextColor(focused ? Ui.accent(prefs) : 0xFF7C8594);
                }
            });
        }

        outer.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        rows.addView(outer);
        rowViews.put(label, outer);
        if (firstRow == null && action != null) firstRow = outer;
    }

    private void hint(String text) {
        TextView h = new TextView(this);
        h.setText(text);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        h.setTextColor(0xFF7C8594);
        h.setPadding(dp(28), dp(14), dp(28), dp(4));
        h.setLineSpacing(dp(3), 1f);
        rows.addView(h);
    }

    private void group(String text) {
        TextView g = new TextView(this);
        g.setText(text);
        g.setAllCaps(true);
        g.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        g.setTextColor(0xFF838C9B);
        g.setLetterSpacing(0.08f);
        g.setPadding(dp(28), dp(18), dp(28), dp(6));
        rows.addView(g);
    }

    // — dialogs —

    private void styleInput(EditText input) {
        GradientDrawable field = new GradientDrawable();
        field.setColor(0xFF232834);
        field.setCornerRadius(dp(8));
        field.setStroke(dp(1), 0x38FFFFFF);
        input.setBackground(field);
        input.setPadding(dp(14), dp(10), dp(14), dp(10));
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
    }

    private LinearLayout dialogBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(28), dp(22), dp(28), dp(22));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF5181C24);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), 0x29FFFFFF);
        box.setBackground(bg);
        Ui.rtl(box);
        return box;
    }

    private void askPlexLogin() {
        final Dialog d = new Dialog(this);
        LinearLayout box = dialogBox();

        TextView t = new TextView(this);
        t.setText(T.of("Вход в Plex"));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(0xFFF2F2F5);
        box.addView(t);

        final TextView status = new TextView(this);
        status.setText(T.of("Создаю код входа…"));
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        status.setTextColor(0xFF8C96A6);
        status.setPadding(0, dp(8), 0, dp(12));
        box.addView(status);

        final TextView codeView = new TextView(this);
        codeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);
        codeView.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        codeView.setTextColor(0xFFFFFFFF);
        codeView.setGravity(Gravity.CENTER);
        codeView.setPadding(0, dp(6), 0, dp(4));
        codeView.setVisibility(View.GONE);
        box.addView(codeView);

        final TextView hint = new TextView(this);
        hint.setText(T.of("Откройте plex.tv/link на телефоне или компьютере и введите код."));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hint.setTextColor(0xFF8C96A6);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, 0, 0, dp(12));
        hint.setVisibility(View.GONE);
        box.addView(hint);

        View cancel = dialogButton(T.of("Отмена"));
        plexCancelled = false;
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                plexCancelled = true;
                d.dismiss();
            }
        });
        box.addView(cancel);

        d.setContentView(box);
        d.show();
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            d.getWindow().setGravity(Gravity.CENTER);
            d.getWindow().setLayout(dp(700), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        d.setOnCancelListener(new android.content.DialogInterface.OnCancelListener() {
            @Override public void onCancel(android.content.DialogInterface di) { plexCancelled = true; }
        });

        final String clientId = prefs.plexClientId();
        new Thread(new Runnable() {
            @Override public void run() {
                final String[] pin = Plex.createPin(clientId);
                if (plexCancelled || isFinishing()) return;
                if (pin == null) {
                    SettingsActivity.this.runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (isFinishing() || !d.isShowing()) return;
                            status.setText(T.of("Не удалось создать код. Проверьте интернет."));
                        }
                    });
                    return;
                }
                final String pinId = pin[0];
                final String code = pin[1];
                SettingsActivity.this.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || !d.isShowing()) return;
                        status.setText(T.of("Жду подтверждения…"));
                        codeView.setText(code);
                        codeView.setVisibility(View.VISIBLE);
                        hint.setVisibility(View.VISIBLE);
                    }
                });
                for (int i = 0; i < 150 && !plexCancelled && !isFinishing(); i++) {
                    String token = Plex.pollPin(clientId, pinId);
                    if (token != null) {
                        final String tkn = token;
                        SettingsActivity.this.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (isFinishing() || plexCancelled) return;
                                prefs.plexToken(tkn);
                                if (d.isShowing()) d.dismiss();
                                focusRow = T.of("Plex");
                                rebuild();
                                Toast.makeText(SettingsActivity.this, T.of("Plex подключён"), Toast.LENGTH_SHORT).show();
                            }
                        });
                        return;
                    }
                    try {
                        Thread.sleep(2000);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                SettingsActivity.this.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || !d.isShowing()) return;
                        status.setText(T.of("Код истёк. Попробуйте ещё раз."));
                    }
                });
            }
        }).start();
    }

    private void askProxy(final boolean images) {
        final String rowLabel = T.of(images ? "Свой прокси картинок" : "Свой прокси API");
        final Dialog d = new Dialog(this);
        LinearLayout box = dialogBox();

        TextView t = new TextView(this);
        t.setText(rowLabel);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(0xFFF2F2F5);
        box.addView(t);

        TextView hint = new TextView(this);
        hint.setText(T.of(images
                ? "Например https://imagetmdb.com — адрес, к которому дописывается путь картинки"
                : "Например https://apitmdb.cub.red/3 — адрес, к которому дописывается путь запроса"));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hint.setTextColor(0xFF8C96A6);
        hint.setPadding(0, dp(6), 0, dp(12));
        box.addView(hint);

        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(images ? prefs.tmdbImageProxy() : prefs.tmdbApiProxy());
        input.setSelection(input.getText().length());
        input.setTextColor(0xFFE6E1E6);
        styleInput(input);
        box.addView(input);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, dp(16), 0, 0);

        View save = dialogButton(T.of("Сохранить"));
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String value = Proxy.trimEnd(input.getText().toString());
                if (images) prefs.tmdbImageProxy(value); else prefs.tmdbApiProxy(value);
                d.dismiss();
                focusRow = rowLabel;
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
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            d.getWindow().setGravity(Gravity.CENTER);
            d.getWindow().setLayout(dp(700), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        input.requestFocus();
    }

    private void askKey(final String heading, String hintText, String current, String placeholder,
                        final KeySaver saver, final String focusLabel) {
        final Dialog d = new Dialog(this);
        LinearLayout box = dialogBox();

        TextView t = new TextView(this);
        t.setText(T.of(heading));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(0xFFF2F2F5);
        box.addView(t);

        TextView hint = new TextView(this);
        hint.setText(T.of(hintText));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hint.setTextColor(0xFF8C96A6);
        hint.setPadding(0, dp(6), 0, dp(12));
        box.addView(hint);

        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(current == null ? "" : current);
        input.setSelection(input.getText().length());
        input.setHint(placeholder == null ? "" : placeholder);
        input.setTextColor(0xFFE8E8EA);
        input.setHintTextColor(0xFF6E7685);
        styleInput(input);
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
        Io.net(new Runnable() {
            @Override public void run() {
                final boolean ok = Tmdb.checkKey(SettingsActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(SettingsActivity.this,
                                ok ? T.of("Ключ рабочий") : T.of("Ключ не принят TMDB"), Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void askClearCache() {
        askConfirm(T.of("Очистить кеш картинок?"),
                T.of("Постеры загрузятся заново при следующем запуске"),
                T.of("Кеш картинок"),
                new Runnable() {
                    @Override public void run() {
                        DiskCache.clearImages(SettingsActivity.this);
                        ImageLoader.clearMemory();
                    }
                });
    }

    private void askClearMetaCache() {
        askConfirm(T.of("Очистить кеш описаний?"),
                T.of("Описания и метаданные TMDB загрузятся заново"),
                T.of("Кеш описаний"),
                new Runnable() {
                    @Override public void run() {
                        DiskCache.clearMeta(SettingsActivity.this);
                        new PosterStore(SettingsActivity.this).clear();
                    }
                });
    }

    private void askConfirm(String titleText, String subtitleText, final String focusLabel,
                            final Runnable onConfirm) {
        final Dialog d = new Dialog(this);
        LinearLayout box = dialogBox();

        TextView t = new TextView(this);
        t.setText(titleText);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(0xFFF2F2F5);
        box.addView(t);

        TextView sub = new TextView(this);
        sub.setText(subtitleText);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        sub.setTextColor(0xFF9C9CA6);
        sub.setPadding(0, dp(8), 0, dp(16));
        box.addView(sub);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);

        View ok = dialogButton(T.of("Очистить"));
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                onConfirm.run();
                d.dismiss();
                focusRow = focusLabel;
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
        b.setPadding(dp(24), dp(12), dp(24), dp(12));
        b.setFocusable(true);
        b.setClickable(true);
        b.setTextColor(0xFFE6E1E6);
        b.setBackground(dialogBtnFace(false));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                b.setBackground(dialogBtnFace(focused));
                b.setTextColor(focused ? 0xFFFFFFFF : 0xFFE6E1E6);
            }
        });
        return b;
    }

    private Drawable dialogBtnFace(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(10));
        if (focused) {
            d.setColor(0xFF283442);
            d.setStroke(dp(2), Ui.accent(prefs));
        } else {
            d.setColor(0xFF222630);
            d.setStroke(dp(1), 0x26FFFFFF);
        }
        return d;
    }

    // — helpers —

    private String currentHomePackage() {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo ri = getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        return ri == null || ri.activityInfo == null ? null : ri.activityInfo.packageName;
    }

    private String homeStatus() {
        String pkg = currentHomePackage();
        if (getPackageName().equals(pkg)) return T.of("уже выбран");
        if (pkg == null || "android".equals(pkg)) return T.of("не выбран");
        try {
            CharSequence label = getPackageManager().getApplicationLabel(
                    getPackageManager().getApplicationInfo(pkg, 0));
            return T.of("сейчас: ") + (label == null ? pkg : label.toString());
        } catch (Exception e) {
            return T.of("сейчас: ") + pkg;
        }
    }

    private boolean hasRealHandler(Intent intent) {
        ResolveInfo ri = getPackageManager().resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
        return ri != null && ri.activityInfo != null && !ri.activityInfo.name.contains("EmptyStub");
    }

    private void openHomeChooser() {
        String cur = currentHomePackage();
        if (getPackageName().equals(cur)) {
            Intent homeSettings = new Intent(Settings.ACTION_HOME_SETTINGS);
            if (hasRealHandler(homeSettings)) {
                refreshOnResume = true;
                try {
                    startActivity(homeSettings);
                    return;
                } catch (Throwable ignored) {
                }
            }
            Toast.makeText(this, T.of("Уже установлен главным экраном"), Toast.LENGTH_SHORT).show();
            return;
        }

        if (cur == null || "android".equals(cur)) {
            refreshOnResume = true;
            try {
                Intent home = new Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_HOME)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(home);
                return;
            } catch (Throwable ignored) {
            }
        }

        if (Build.VERSION.SDK_INT >= 29) {
            try {
                Object rm = getSystemService("role");
                if (rm != null) {
                    Intent roleIntent = (Intent) rm.getClass()
                            .getMethod("createRequestRoleIntent", String.class)
                            .invoke(rm, "android.app.role.HOME");
                    if (roleIntent != null) {
                        refreshOnResume = true;
                        startActivityForResult(roleIntent, REQ_HOME_ROLE);
                        return;
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        Intent homeSettings = new Intent(Settings.ACTION_HOME_SETTINGS);
        if (hasRealHandler(homeSettings)) {
            refreshOnResume = true;
            try {
                startActivity(homeSettings);
                return;
            } catch (Throwable ignored) {
            }
        }

        if (cur != null && !cur.isEmpty()) {
            Toast.makeText(this,
                    T.of("Нажмите «Удалить настройки по умолчанию», затем кнопку «Домой»"),
                    Toast.LENGTH_LONG).show();
            refreshOnResume = true;
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + cur)));
                return;
            } catch (Throwable ignored) {
            }
        }

        try {
            refreshOnResume = true;
            startActivity(new Intent(Settings.ACTION_APPLICATION_SETTINGS));
        } catch (Throwable e) {
            refreshOnResume = false;
            Toast.makeText(this,
                    T.of("Откройте «Настройки ТВ → Приложения → Главный экран»"),
                    Toast.LENGTH_LONG).show();
        }
    }

    private int cacheLimitIndex() {
        int mb = prefs.imageCacheMb();
        return mb <= 128 ? 0 : mb <= 256 ? 1 : mb <= 512 ? 2 : 3;
    }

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

    private void buildWeatherFieldsRows() {
        switchRow(T.of("Город"), prefs.weatherShowCity(), new Setter() {
            @Override public void set(boolean v) { prefs.weatherShowCity(v); }
        });
        switchRow(T.of("Условия и осадки"), prefs.weatherShowCondition(), new Setter() {
            @Override public void set(boolean v) { prefs.weatherShowCondition(v); }
        });
        switchRow(T.of("Ощущается как"), prefs.weatherShowFeels(), new Setter() {
            @Override public void set(boolean v) { prefs.weatherShowFeels(v); }
        });
        switchRow(T.of("Ветер"), prefs.weatherShowWind(), new Setter() {
            @Override public void set(boolean v) { prefs.weatherShowWind(v); }
        });
        switchRow(T.of("Влажность"), prefs.weatherShowHumidity(), new Setter() {
            @Override public void set(boolean v) { prefs.weatherShowHumidity(v); }
        });
        switchRow(T.of("Давление"), prefs.weatherShowPressure(), new Setter() {
            @Override public void set(boolean v) { prefs.weatherShowPressure(v); }
        });
    }

    private String weatherFieldsSummary() {
        int count = 0;
        if (prefs.weatherShowCity()) count++;
        if (prefs.weatherShowCondition()) count++;
        if (prefs.weatherShowFeels()) count++;
        if (prefs.weatherShowWind()) count++;
        if (prefs.weatherShowHumidity()) count++;
        if (prefs.weatherShowPressure()) count++;
        if (count == 6) return T.of("все");
        if (count == 0) return T.of("только температура");
        return count + " / 6";
    }

    private void buildBlockedAppsRows() {
        hint(T.of("Загрузка…"));
        Io.net(new Runnable() {
            @Override public void run() {
                final List<SearchApps.Candidate> list = SearchApps.candidates(SettingsActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || level != 8) return;
                        rows.removeAllViews();
                        rowViews.clear();
                        firstRow = null;
                        if (list.isEmpty()) {
                            hint(T.of("Ничего не найдено"));
                            return;
                        }
                        for (SearchApps.Candidate cand : list) {
                            final String pkg = cand.app.pkg;
                            boolean on = SearchApps.isEnabled(SettingsActivity.this, prefs, pkg);
                            switchRow(cand.app.label, on, new Setter() {
                                @Override public void set(boolean v) {
                                    SearchApps.setEnabled(prefs, pkg, v);
                                }
                            });
                        }
                        if (firstRow != null) {
                            final View f = firstRow;
                            f.post(new Runnable() {
                                @Override public void run() { f.requestFocus(); }
                            });
                        }
                    }
                });
            }
        });
    }

    private String citySummary() {
        String city = prefs.geoCity();
        if (prefs.geoManual() && !city.isEmpty()) return city;
        return city.isEmpty() ? T.of("по сети") : T.of("по сети") + " (" + city + ")";
    }

    private int weatherProviderIndex() {
        String p = prefs.weatherProvider();
        if (Prefs.WEATHER_YANDEX.equals(p)) return 1;
        if (Prefs.WEATHER_MET_NO.equals(p)) return 2;
        if (Prefs.WEATHER_OPEN_METEO.equals(p)) return 3;
        if (Prefs.WEATHER_WTTR.equals(p)) return 4;
        return 0;
    }

    private int dimIndex() {
        String v = prefs.backdropDim();
        return Prefs.DIM_LOW.equals(v) ? 0 : Prefs.DIM_HIGH.equals(v) ? 2 : 1;
    }

    private int appSortIndex() {
        String s = prefs.appSort();
        if (Prefs.SORT_COUNT.equals(s)) return 1;
        if (Prefs.SORT_MANUAL.equals(s)) return 2;
        return 0;
    }

    private int scopeIndex() {
        String v = prefs.searchScope();
        return Prefs.SCOPE_LOCAL.equals(v) ? 0 : Prefs.SCOPE_GLOBAL.equals(v) ? 2 : 1;
    }

    private int searchBgIndex() {
        return Prefs.SEARCH_BG_WALLPAPER.equals(prefs.searchBackground()) ? 1 : 0;
    }

    private int defaultBgThemeIndex() {
        if (Wallpaper.has(this)) return 8;
        String v = prefs.defaultBgTheme();
        if (Prefs.BG_CINEMA.equals(v)) return 1;
        if (Prefs.BG_NATURE.equals(v)) return 2;
        if (Prefs.BG_SPACE.equals(v)) return 3;
        if (Prefs.BG_CITY.equals(v)) return 4;
        if (Prefs.BG_MOUNTAINS.equals(v)) return 5;
        if (Prefs.BG_OCEAN.equals(v)) return 6;
        if (Prefs.BG_MINIMAL.equals(v)) return 7;
        if (Prefs.BG_NONE.equals(v)) return 9;
        return 0;
    }

    private int tvInputsIndex() {
        String v = prefs.tvInputsMode();
        return Prefs.TV_INPUTS_SHOW.equals(v) ? 1 : Prefs.TV_INPUTS_HIDE.equals(v) ? 2 : 0;
    }

    private int sizeIndex() {
        String v = prefs.posterSize();
        return Prefs.SMALL.equals(v) ? 0 : Prefs.LARGE.equals(v) ? 2 : 1;
    }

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

    private Drawable movingFace() {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF2D3948);
        GradientDrawable bar = new GradientDrawable();
        bar.setColor(Ui.accent(prefs));
        LayerDrawable ld = new LayerDrawable(new Drawable[]{bg, bar});
        ld.setLayerGravity(1, T.isArabic() ? Gravity.END : Gravity.START);
        ld.setLayerWidth(1, dp(4));
        return ld;
    }

    private Drawable face(boolean focused) {
        if (!focused) return new ColorDrawable(0x00000000);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF232F3D);
        GradientDrawable bar = new GradientDrawable();
        bar.setColor(Ui.accent(prefs));
        LayerDrawable ld = new LayerDrawable(new Drawable[]{bg, bar});
        ld.setLayerGravity(1, T.isArabic() ? Gravity.END : Gravity.START);
        ld.setLayerWidth(1, dp(4));
        return ld;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    interface Setter { void set(boolean value); }

    interface KeySaver { void save(String key); }

    interface Picker { void pick(int index); }
}
