package com.nsof.tvhistory;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Interface language. The Russian text is the key; the English and Arabic tables sit next to it.
 * The language comes from the system (Russian → Russian, Arabic → Arabic, anything else → English).
 */
final class T {

    static final String RU = "ru", EN_CODE = "en", AR_CODE = "ar";

    private static String lang;

    private static final Map<String, String> EN = new HashMap<>();
    private static final Map<String, String> AR = new HashMap<>();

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
        EN.put("Пока нечего показывать.\n\nЗапустите фильм или серию в Кинопоиске или Plex — ", "Nothing to show yet.\n\nStart a film or an episode in Kinopoisk or Plex — ");
        EN.put("просмотр появится здесь, а приложения добавят своё в избранное.", "it will appear here, and the apps will add their own favourites.");
        EN.put("   ↑↓ переместить · ОК готово", "   ↑↓ move · OK done");
        EN.put("Без названия", "Untitled");
        EN.put("Перейти в приложение", "Open the app");
        EN.put("Перейти в ", "Open in ");
        EN.put("Описание не найдено.", "No description found.");
        EN.put("Другое", "Other");
        EN.put("записей", "rows");
        EN.put("Порядок полок меняется стрелками здесь же; выбранный порядок — «Вручную»",
                "The order is changed with the arrows right here; the mode becomes Manual");
        EN.put("Полки: стрелки меняют порядок, «Да/Нет» — показывать",
                "Shelves: the arrows change the order, Yes/No shows or hides");
        EN.put("Продолжить просмотр", "Continue watching");
        EN.put("Избранное", "Favourites");
        EN.put("Этот сервис не дал ссылку на запуск", "This service gave no link to open");
        EN.put("Не удалось открыть: ", "Could not open: ");
        EN.put("Отображение", "Display");
        EN.put("вернуть", "restore");
        EN.put("Все сразу", "All at once");
        EN.put("Скрытые позиции", "Hidden items");
        EN.put("Ничего не скрыто: всё, что нашли сервисы, показывается на полках",
                "Nothing is hidden: everything the services found is shown on the shelves");
        EN.put("Скрытое из истории", "Hidden from history");
        EN.put("Скрытое из избранного", "Hidden from favourites");
        EN.put("Вернуть всё из истории", "Restore all from history");
        EN.put("Вернуть всё из избранного", "Restore all from favourites");
        EN.put("Интерфейс", "Interface");
        EN.put("Постеры", "Posters");
        EN.put("Кинопоиск", "Kinopoisk");
        EN.put("Ключ и прокси", "Key and proxy");
        EN.put("Кеш", "Cache");
        EN.put("Полки", "Shelves");
        EN.put("Нажатия", "Presses");
        EN.put("Источники данных", "Data sources");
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
        EN.put("«Вручную» расставляется на главном экране: влево на первой карточке, затем ↑↓ и ОК", "Manual order is made on the main screen: left on the first card, then ↑↓ and OK");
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
        EN.put("Скрытые позиции остаются в сервисе, но не показываются на полках", "Hidden titles stay in the service, they just do not appear on the shelves");
        EN.put("Версия", "Version");
        EN.put("Сборка", "Source");
        EN.put("Приложение читает ряды Android TV и показывает постеры и описания из TMDB", "The app reads Android TV rows and shows posters and descriptions from TMDB");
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
        EN.put("Арабский", "Arabic");
        EN.put("Какие полки показывать", "Which shelves to show");
        EN.put("Прокси TMDB", "TMDB proxy");
        EN.put("Автоматически", "Automatic");
        EN.put("Только через прокси", "Proxy only");
        EN.put("Выключено", "Off");
        EN.put("Свой прокси API", "Own API proxy");
        EN.put("Свой прокси картинок", "Own image proxy");
        EN.put("не задан", "not set");
        EN.put("Источник данных", "Data source");
        EN.put("Если адрес TMDB не отвечает, приложение само переключается на зеркала",
                "If the TMDB host does not answer, the app switches to mirrors by itself");
        EN.put("прямой адрес", "direct address");
        EN.put("Например https://imagetmdb.com — адрес, к которому дописывается путь картинки",
                "For example https://imagetmdb.com — the address an image path is appended to");
        EN.put("Например https://apitmdb.cub.red/3 — адрес, к которому дописывается путь запроса",
                "For example https://apitmdb.cub.red/3 — the address a request path is appended to");
    }

    static {
        AR.put("Продолжить просмотр", "متابعة المشاهدة");
        AR.put("Избранное · ", "المفضلة · ");
        AR.put("История", "السجل");
        AR.put("Настройки", "الإعدادات");
        AR.put("Назад", "رجوع");
        AR.put("Назад — к списку настроек", "رجوع إلى قائمة الإعدادات");
        AR.put("Отмена", "إلغاء");
        AR.put("Скрыть", "إخفاء");
        AR.put("Скрыто: ", "المخفي: ");
        AR.put("  ·  вернуть всё", "  ·  استعادة الكل");
        AR.put("Пока пусто. Запустите фильм — он появится здесь.", "لا شيء بعد. شغّل فيلمًا وسيظهر هنا.");
        AR.put("Пока нечего показывать.\n\nЗапустите фильм или серию в Кинопоиске или Plex — ", "لا يوجد ما يُعرض بعد.\n\nشغّل فيلمًا أو حلقة في Kinopoisk أو Plex — ");
        AR.put("просмотр появится здесь, а приложения добавят своё в избранное.", "ستظهر المشاهدة هنا، وستضيف التطبيقات مفضلاتها.");
        AR.put("   ↑↓ переместить · ОК готово", "   ↑↓ للنقل · OK للإنهاء");
        AR.put("Без названия", "بدون عنوان");
        AR.put("Перейти в приложение", "فتح التطبيق");
        AR.put("Перейти в ", "فتح في ");
        AR.put("Описание не найдено.", "لا يوجد وصف.");
        AR.put("Другое", "أخرى");
        AR.put("записей", "صفوف");
        AR.put("Порядок полок меняется стрелками здесь же; выбранный порядок — «Вручную»",
                "يُغيَّر الترتيب بالأسهم هنا، ويصبح الوضع «يدويًا»");
        AR.put("Полки: стрелки меняют порядок, «Да/Нет» — показывать",
                "الأرفف: الأسهم تغيّر الترتيب، و«نعم/لا» تُظهر أو تُخفي");
        AR.put("Избранное", "المفضلة");
        AR.put("Этот сервис не дал ссылку на запуск", "هذا التطبيق لم يوفّر رابطًا للفتح");
        AR.put("Не удалось открыть: ", "تعذّر الفتح: ");
        AR.put("Отображение", "العرض");
        AR.put("вернуть", "استعادة");
        AR.put("Все сразу", "الكل مرة واحدة");
        AR.put("Скрытые позиции", "العناصر المخفية");
        AR.put("Ничего не скрыто: всё, что нашли сервисы, показывается на полках",
                "لا شيء مخفي: كل ما وجدته الخدمات يظهر على الرفوف");
        AR.put("Скрытое из истории", "مخفي من السجل");
        AR.put("Скрытое из избранного", "مخفي من المفضلة");
        AR.put("Вернуть всё из истории", "استعادة الكل من السجل");
        AR.put("Вернуть всё из избранного", "استعادة الكل من المفضلة");
        AR.put("Интерфейс", "الواجهة");
        AR.put("Постеры", "الملصقات");
        AR.put("Кинопоиск", "كينوبويسك");
        AR.put("Ключ и прокси", "المفتاح والوكيل");
        AR.put("Кеш", "الذاكرة المؤقتة");
        AR.put("Полки", "الأرفف");
        AR.put("Нажатия", "الضغطات");
        AR.put("Источники данных", "مصادر البيانات");
        AR.put("Скрытое", "المخفي");
        AR.put("О приложении", "حول التطبيق");
        AR.put("Язык интерфейса", "لغة الواجهة");
        AR.put("Как в системе", "لغة النظام");
        AR.put("Как в интерфейсе", "مثل الواجهة");
        AR.put("Доступно обновление ", "تحديث متاح: ");
        AR.put("Обновить", "تحديث");
        AR.put("Что нового", "ما الجديد");
        AR.put("Список изменений пуст", "لا توجد ملاحظات");
        AR.put("Скачиваю обновление…", "جارٍ تنزيل التحديث…");
        AR.put("Не удалось скачать обновление: ", "تعذّر تنزيل التحديث: ");
        AR.put("Проверить обновления", "التحقق من التحديثات");
        AR.put("Обновления", "التحديثات");
        AR.put("Проверять при запуске", "التحقق عند التشغيل");
        AR.put("У вас последняя версия", "لديك أحدث إصدار");
        AR.put("Не удалось проверить обновления", "تعذّر التحقق من التحديثات");
        AR.put("Разрешите установку", "السماح بالتثبيت");
        AR.put("Разрешить", "سماح");
        AR.put("Русский", "الروسية");
        AR.put("Английский", "الإنجليزية");
        AR.put("Цветовая схема", "نظام الألوان");
        AR.put("Размер постеров", "حجم الملصقات");
        AR.put("Маленькие", "صغير");
        AR.put("Средние", "متوسط");
        AR.put("Большие", "كبير");
        AR.put("Метка приложения на постере", "اسم التطبيق على الملصق");
        AR.put("Сезон и серия на карточке", "الموسم والحلقة على البطاقة");
        AR.put("Полка «Продолжить просмотр»", "رف «متابعة المشاهدة»");
        AR.put("Полки «Избранное»", "أرفف «المفضلة»");
        AR.put("Прятать рекламу Кинопоиска", "إخفاء إعلانات Kinopoisk");
        AR.put("Сортировка полок", "ترتيب الأرفف");
        AR.put("По названию", "بالاسم");
        AR.put("По количеству", "بالعدد");
        AR.put("По свежести", "بالحداثة");
        AR.put("Вручную", "يدويًا");
        AR.put("«Продолжить просмотр»", "«متابعة المشاهدة»");
        AR.put("Сверху", "في الأعلى");
        AR.put("Снизу", "في الأسفل");
        AR.put("Порядок внутри полки", "الترتيب داخل الرف");
        AR.put("«Вручную» расставляется на главном экране: влево на первой карточке, затем ↑↓ и ОК", "«يدويًا» يُرتَّب في الشاشة الرئيسية: يسارًا على أول بطاقة، ثم ↑↓ و OK");
        AR.put("ОК на карточке", "OK على البطاقة");
        AR.put("Страница фильма", "صفحة العمل");
        AR.put("Сразу в сервис", "مباشرة إلى التطبيق");
        AR.put("Долгое ОК: меню «Скрыть»", "ضغط OK المطوّل: قائمة «إخفاء»");
        AR.put("Ключ TMDB", "مفتاح TMDB");
        AR.put("свой", "خاص");
        AR.put("встроенный", "مضمَّن");
        AR.put("Проверить ключ", "اختبار المفتاح");
        AR.put("запрос", "طلب");
        AR.put("Язык данных TMDB", "لغة بيانات TMDB");
        AR.put("Описания обновлять", "تحديث الأوصاف");
        AR.put("7 дней", "7 أيام");
        AR.put("14 дней", "14 يومًا");
        AR.put("30 дней", "30 يومًا");
        AR.put("Никогда", "أبدًا");
        AR.put("Кеш картинок", "ذاكرة الصور");
        AR.put(" из ", " من ");
        AR.put(" МБ", " ميجابايت");
        AR.put("Вернуть все скрытые", "استعادة كل المخفي");
        AR.put("Скрытые позиции остаются в сервисе, но не показываются на полках", "تظل العناصر المخفية في التطبيق ولا تظهر على الأرفف");
        AR.put("Версия", "الإصدار");
        AR.put("Сборка", "المصدر");
        AR.put("Приложение читает ряды Android TV и показывает постеры и описания из TMDB", "يقرأ التطبيق صفوف Android TV ويعرض الملصقات والأوصاف من TMDB");
        AR.put("Да", "نعم");
        AR.put("Нет", "لا");
        AR.put("Ключ TMDB API", "مفتاح TMDB API");
        AR.put("Пусто — используется встроенный из сборки", "فارغ يعني استخدام المفتاح المضمَّن");
        AR.put("Сохранить", "حفظ");
        AR.put("Проверяю…", "جارٍ الاختبار…");
        AR.put("Ключ рабочий", "المفتاح يعمل");
        AR.put("Ключ не принят TMDB", "رفض TMDB المفتاح");
        AR.put("Очистить кеш картинок?", "مسح ذاكرة الصور؟");
        AR.put("Постеры загрузятся заново при следующем запуске", "ستُحمَّل الملصقات من جديد عند التشغيل التالي");
        AR.put("Очистить", "مسح");
        AR.put("Бирюзовая", "فيروزي");
        AR.put("Синяя", "أزرق");
        AR.put("Фиолетовая", "بنفسجي");
        AR.put("Янтарная", "كهرماني");
        AR.put("Зелёная", "أخضر");
        AR.put("Красная", "أحمر");
        AR.put("сериал", "مسلسل");
        AR.put("фильм", "فيلم");
        AR.put(" сезон · ", " الموسم · ");
        AR.put(" серия", " الحلقة");
        AR.put(" сезон, ", " الموسم، ");
        AR.put("Арабский", "العربية");
        AR.put("Какие полки показывать", "أي الأرفف تُعرض");
        AR.put("Прокси TMDB", "وكيل TMDB");
        AR.put("Автоматически", "تلقائي");
        AR.put("Только через прокси", "عبر الوكيل فقط");
        AR.put("Выключено", "متوقف");
        AR.put("Свой прокси API", "وكيل API خاص");
        AR.put("Свой прокси картинок", "وكيل الصور خاص");
        AR.put("не задан", "غير محدد");
        AR.put("Источник данных", "مصدر البيانات");
        AR.put("Если адрес TMDB не отвечает, приложение само переключается на зеркала",
                "إذا لم يستجب عنوان TMDB ينتقل التطبيق تلقائيًا إلى المرايا");
        AR.put("прямой адрес", "العنوان المباشر");
        AR.put("Например https://imagetmdb.com — адрес, к которому дописывается путь картинки",
                "مثال https://imagetmdb.com — يُضاف مسار الصورة إلى هذا العنوان");
        AR.put("Например https://apitmdb.cub.red/3 — адрес, к которому дописывается путь запроса",
                "مثال https://apitmdb.cub.red/3 — يُضاف مسار الطلب إلى هذا العنوان");
    }

    private T() {}

    /** Reads the preference, falling back to the system language. */
    static void init(Prefs prefs) {
        String set = prefs.uiLang();
        if (Prefs.LANG_RU.equals(set)) {
            lang = RU;
        } else if (Prefs.LANG_EN.equals(set)) {
            lang = EN_CODE;
        } else if (Prefs.LANG_AR.equals(set)) {
            lang = AR_CODE;
        } else {
            lang = fromLocale(Locale.getDefault().getLanguage());
        }
    }

    private static String fromLocale(String code) {
        if ("ru".equals(code)) return RU;
        if ("ar".equals(code)) return AR_CODE;
        return EN_CODE;
    }

    static String code() {
        if (lang == null) lang = fromLocale(Locale.getDefault().getLanguage());
        return lang;
    }

    static boolean isRussian() {
        return RU.equals(code());
    }

    static boolean isArabic() {
        return AR_CODE.equals(code());
    }

    /** The same text in the current interface language. Unknown texts pass through unchanged. */
    static String of(String russian) {
        if (russian == null) return null;
        if (isRussian()) return russian;
        Map<String, String> table = isArabic() ? AR : EN;
        String translated = table.get(russian);
        return translated != null ? translated : russian;
    }

    static String seasonEpisode(int season, int episode) {
        if (isRussian()) return season + " сезон · " + episode + " серия";
        if (isArabic()) return "الموسم " + season + " · الحلقة " + episode;
        return "Season " + season + " · Episode " + episode;
    }

    static String hiddenCount(int count) {
        if (isRussian()) return "Скрыто: " + count + "  ·  вернуть всё";
        if (isArabic()) return "المخفي: " + count + "  ·  استعادة الكل";
        return "Hidden: " + count + "  ·  restore all";
    }

    static String cacheSize(long mb, int limitMb) {
        if (isRussian()) return mb + " МБ из " + limitMb + " МБ";
        if (isArabic()) return mb + " ميجابايت من " + limitMb + " ميجابايت";
        return mb + " MB of " + limitMb + " MB";
    }
}
