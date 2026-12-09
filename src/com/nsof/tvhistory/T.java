package com.nsof.tvhistory;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Interface language. The app is written in Russian; this keeps one English table next to it and
 * picks the language from the system (Russian system → Russian, anything else → English).
 */
final class T {

    private static Boolean ru;

    private static final Map<String, String> EN = new HashMap<>();

    static {
        EN.put("Продолжить просмотр", "Continue watching");
        EN.put("Избранное · ", "Favourites · ");
        EN.put("История", "History");
        EN.put("Настройки", "Settings");
        EN.put("Назад", "Back");
        EN.put("Назад — к списку настроек", "Back to the settings list");
        EN.put("Отмена", "Cancel");
        EN.put("Скрыть", "Hide");
        EN.put("Скрыто: ", "Hidden: ");
        EN.put("  ·  вернуть всё", "  ·  restore all");
        EN.put("Пока пусто. Запустите фильм — он появится здесь.", "Nothing yet. Start a film and it shows up here.");
        EN.put("Пока нечего показывать.\n\nЗапустите фильм или серию в Кинопоиске или Plex — ",
                "Nothing to show yet.\n\nStart a film or an episode in Kinopoisk or Plex — ");
        EN.put("просмотр появится здесь, а приложения добавят своё в избранное.",
                "it will appear here, and the apps will add their own favourites.");
        EN.put("   ↑↓ переместить · ОК готово", "   ↑↓ move · OK done");
        EN.put("Без названия", "Untitled");
        EN.put("Перейти в приложение", "Open the app");
        EN.put("Перейти в ", "Open in ");
        EN.put("Описание не найдено.", "No description found.");
        EN.put("Этот сервис не дал ссылку на запуск", "This service gave no link to open");
        EN.put("Не удалось открыть: ", "Could not open: ");

        EN.put("Отображение", "Display");
        EN.put("Полки", "Shelves");
        EN.put("Нажатия", "Presses");
        EN.put("TMDB и кеш", "TMDB and cache");
        EN.put("Скрытое", "Hidden");
        EN.put("О приложении", "About");
        EN.put("Язык интерфейса", "Interface language");
        EN.put("Как в системе", "System language");
        EN.put("Как в интерфейсе", "Same as the interface");
        EN.put("Доступно обновление ", "Update available: ");
        EN.put("Обновить", "Update");
        EN.put("Что нового", "What's new");
        EN.put("Список изменений пуст", "No release notes");
        EN.put("Скачиваю обновление…", "Downloading the update…");
        EN.put("Не удалось скачать обновление: ", "Could not download the update: ");
        EN.put("Проверить обновления", "Check for updates");
        EN.put("Обновления", "Updates");
        EN.put("Проверять при запуске", "Check on start");
        EN.put("У вас последняя версия", "You have the latest version");
        EN.put("Не удалось проверить обновления", "Could not check for updates");
        EN.put("Разрешите установку", "Allow the install");
        EN.put("Разрешить", "Allow");
        EN.put("Русский", "Russian");
        EN.put("Английский", "English");
        EN.put("Цветовая схема", "Colour scheme");
        EN.put("Размер постеров", "Poster size");
        EN.put("Маленькие", "Small");
        EN.put("Средние", "Medium");
        EN.put("Большие", "Large");
        EN.put("Метка приложения на постере", "App label on the poster");
        EN.put("Сезон и серия на карточке", "Season and episode on the card");
        EN.put("Полка «Продолжить просмотр»", "\"Continue watching\" shelf");
        EN.put("Полки «Избранное»", "\"Favourites\" shelves");
        EN.put("Прятать рекламу Кинопоиска", "Hide Kinopoisk adverts");
        EN.put("Сортировка полок", "Shelf order");
        EN.put("По названию", "By name");
        EN.put("По количеству", "By count");
        EN.put("По свежести", "By recency");
        EN.put("Вручную", "Manual");
        EN.put("«Продолжить просмотр»", "\"Continue watching\"");
        EN.put("Сверху", "On top");
        EN.put("Снизу", "At the bottom");
        EN.put("Порядок внутри полки", "Order inside a shelf");
        EN.put("«Вручную» расставляется на главном экране: влево на первой карточке, затем ↑↓ и ОК",
                "Manual order is made on the main screen: left on the first card, then ↑↓ and OK");
        EN.put("ОК на карточке", "OK on a card");
        EN.put("Страница фильма", "Title page");
        EN.put("Сразу в сервис", "Straight into the service");
        EN.put("Долгое ОК: меню «Скрыть»", "Held OK: the Hide menu");
        EN.put("Ключ TMDB", "TMDB key");
        EN.put("свой", "own");
        EN.put("встроенный", "built-in");
        EN.put("Проверить ключ", "Check the key");
        EN.put("запрос", "request");
        EN.put("Язык данных TMDB", "TMDB data language");
        EN.put("Описания обновлять", "Refresh descriptions");
        EN.put("7 дней", "7 days");
        EN.put("14 дней", "14 days");
        EN.put("30 дней", "30 days");
        EN.put("Никогда", "Never");
        EN.put("Кеш картинок", "Image cache");
        EN.put(" из ", " of ");
        EN.put(" МБ", " MB");
        EN.put("Вернуть все скрытые", "Restore all hidden");
        EN.put("Скрытые позиции остаются в сервисе, но не показываются на полках",
                "Hidden titles stay in the service, they just do not appear on the shelves");
        EN.put("Версия", "Version");
        EN.put("Сборка", "Source");
        EN.put("Приложение читает ряды Android TV и показывает постеры и описания из TMDB",
                "The app reads Android TV rows and shows posters and descriptions from TMDB");
        EN.put("Да", "Yes");
        EN.put("Нет", "No");
        EN.put("Ключ TMDB API", "TMDB API key");
        EN.put("Пусто — используется встроенный из сборки", "Empty means the key built into the app");
        EN.put("Сохранить", "Save");
        EN.put("Проверяю…", "Checking…");
        EN.put("Ключ рабочий", "The key works");
        EN.put("Ключ не принят TMDB", "TMDB rejected the key");
        EN.put("Очистить кеш картинок?", "Clear the image cache?");
        EN.put("Постеры загрузятся заново при следующем запуске", "Posters will be downloaded again on the next launch");
        EN.put("Очистить", "Clear");

        EN.put("Бирюзовая", "Teal");
        EN.put("Синяя", "Blue");
        EN.put("Фиолетовая", "Violet");
        EN.put("Янтарная", "Amber");
        EN.put("Зелёная", "Green");
        EN.put("Красная", "Red");

        EN.put("сериал", "series");
        EN.put("фильм", "film");
        EN.put(" сезон · ", " season · ");
        EN.put(" серия", " episode");
        EN.put(" сезон, ", " season, ");
    }

    private T() {}

    /** Reads the preference, falling back to the system language. */
    static void init(Prefs prefs) {
        String set = prefs.uiLang();
        if (Prefs.LANG_RU.equals(set)) {
            ru = true;
        } else if (Prefs.LANG_EN.equals(set)) {
            ru = false;
        } else {
            ru = "ru".equals(Locale.getDefault().getLanguage());
        }
    }

    static boolean isRussian() {
        if (ru == null) ru = "ru".equals(Locale.getDefault().getLanguage());
        return ru;
    }

    /** The same text in the current interface language. Unknown texts pass through unchanged. */
    static String of(String russian) {
        if (russian == null || isRussian()) return russian;
        String en = EN.get(russian);
        return en != null ? en : russian;
    }

    static String seasonEpisode(int season, int episode) {
        if (isRussian()) return season + " сезон · " + episode + " серия";
        return "Season " + season + " · Episode " + episode;
    }

    static String hiddenCount(int count) {
        return isRussian()
                ? "Скрыто: " + count + "  ·  вернуть всё"
                : "Hidden: " + count + "  ·  restore all";
    }

    static String cacheSize(long mb, int limitMb) {
        return isRussian() ? mb + " МБ из " + limitMb + " МБ" : mb + " MB of " + limitMb + " MB";
    }
}
