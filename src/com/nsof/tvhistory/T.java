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
        EN.put("Поиск", "Search");
        EN.put("Кнопка «Поиск» в шапке", "Search button in header");
        EN.put("Введите запрос", "Type a query");
        EN.put("Пробел", "Space");
        EN.put("Ничего не найдено", "Nothing found");
        EN.put("Искать через Google", "Search with Google");
        EN.put("Искать в ", "Search in ");
        EN.put("Смотреть в ", "Watch in ");
        EN.put("Смотреть", "Watch");
        EN.put("Область поиска", "Search scope");
        EN.put("Только локальный", "Local only");
        EN.put("Локальный + глобальный", "Local + global");
        EN.put("Только глобальный", "Global only");
        EN.put("Фон поиска", "Search background");
        EN.put("Добавлять год в поиск", "Add year to search");
        EN.put("не подключён", "not connected");
        EN.put("подключён", "connected");
        EN.put("Вход в Plex", "Sign in to Plex");
        EN.put("Создаю код входа…", "Creating sign-in code…");
        EN.put("Жду подтверждения…", "Waiting for confirmation…");
        EN.put("Откройте plex.tv/link на телефоне или компьютере и введите код.", "Open plex.tv/link on your phone or computer and enter the code.");
        EN.put("Не удалось создать код. Проверьте интернет.", "Couldn't create the code. Check your connection.");
        EN.put("Код истёк. Попробуйте ещё раз.", "The code expired. Try again.");
        EN.put("Plex подключён", "Plex connected");
        EN.put("Запретные приложения", "Blocked apps");
        EN.put("Приложения в поиске", "Apps in search");
        EN.put("все", "all");
        EN.put("скрыто: ", "hidden: ");
        EN.put("Поиск…", "Searching…");
        EN.put("Не удалось распознать речь", "Couldn't recognize speech");
        EN.put("Нет разрешения на микрофон", "Microphone permission denied");
        EN.put("Разрешите доступ к микрофону в настройках приложения", "Allow microphone access in app settings");
        EN.put("Область поиска, «Где смотреть», Plex", "Search scope, \"Where to watch\", Plex");
        EN.put("Тёмный", "Dark");
        EN.put("Как на главном", "Same as home");
        EN.put("История и избранное", "History and favourites");
        EN.put("Глобальный поиск", "Global search");
        EN.put("Слушаю…", "Listening…");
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
        EN.put("Пульт", "Remote");
        EN.put("Метаданные", "Metadata");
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
        EN.put("Приложения", "Apps");
        EN.put("Все приложения", "All apps");
        EN.put("Приложений не найдено", "No apps found");
        EN.put("ТВ и входы", "TV and inputs");
        EN.put("Настройки ТВ", "TV settings");
        EN.put("Продолжить просмотр в ", "Continue watching in ");
        EN.put("Избранное из ", "Favourites from ");
        EN.put("Переместить", "Move");
        EN.put("Скрыть с полки", "Hide from shelf");
        EN.put("Открыть", "Open");
        EN.put("Добавить на полку", "Add to shelf");
        EN.put("Удалить", "Uninstall");
        EN.put("Добавлено на полку", "Added to shelf");
        EN.put("Не удалось открыть", "Could not open");
        EN.put("Входы и сигналы ТВ", "TV inputs and sources");
        EN.put("Выберите источник сигнала или ТВ-каналы", "Select a source or TV channels");
        EN.put("← → ↑ ↓  Выбор   •   OK  Включить   •   Назад  Закрыть",
                "← → ↑ ↓  Select   •   OK  Open   •   Back  Close");
        EN.put("ОК — открыть   •   Долгое ОК — меню   •   Назад — закрыть",
                "OK — open   •   Hold OK — menu   •   Back — close");
        EN.put("Входов не найдено", "No inputs found");
        EN.put("Открыть приложения", "Open apps");
        EN.put("Системные настройки", "System settings");
        EN.put("Не удалось загрузить историю просмотра", "Could not load watch history");
        EN.put("Продолжить просмотр · осталось ", "Continue watching · ");
        EN.put(" мин", " min left");
        EN.put("Фон", "Background");
        EN.put("Обои", "Wallpaper");
        EN.put("выбраны", "selected");
        EN.put("нет", "none");
        EN.put("Убрать обои", "Remove wallpaper");
        EN.put("Не удалось открыть выбор файла", "Could not open the file picker");
        EN.put("Обои сохранены", "Wallpaper saved");
        EN.put("Фон по умолчанию", "Default background");
        EN.put("Фон экрана", "Screen background");
        EN.put("Своя картинка", "Custom image");
        EN.put("Фон полки приложений", "Apps row background");
        EN.put("Стандартный фон", "Standard background");
        EN.put("Кадр первого фильма", "First movie backdrop");
        EN.put("Случайный кадр приложения", "Random app backdrop");
        EN.put("Фото дня (Bing)", "Bing Photo of the Day");
        EN.put("Кадры из кино", "Cinema backdrops");
        EN.put("Природа", "Nature");
        EN.put("Космос", "Space");
        EN.put("Ночной город", "Night city");
        EN.put("Горы", "Mountains");
        EN.put("Океан", "Ocean");
        EN.put("Минимализм", "Minimalism");
        EN.put("Нет (тёмный)", "None (dark)");
        EN.put("Обновить фон", "Refresh background");
        EN.put("новая картинка", "new image");
        EN.put("Загрузка…", "Loading…");
        EN.put("Фон обновлён", "Background updated");
        EN.put("Не удалось загрузить фон", "Could not load background");
        EN.put("Не удалось сохранить", "Could not save");
        EN.put("Погода", "Weather");
        EN.put("Город", "City");
        EN.put("по сети", "from network");
        EN.put("Город сохранён", "City saved");
        EN.put("Город не найден", "City not found");
        EN.put("Город для погоды", "City for weather");
        EN.put("Пусто — определяется по сети", "Empty — detect from network");
        EN.put("Сделать главным экраном", "Set as home screen");
        EN.put("Откройте «Настройки ТВ → Приложения → Главный экран»",
                "Open TV settings → Apps → Home screen");
        EN.put("Приложения на полке", "Apps on the shelf");
        EN.put("Порядок приложений", "App order");
        EN.put("ОК — взять приложение, ▲▼ — двигать, ОК — готово",
                "OK — pick up app, ▲▼ — move, OK — done");
        EN.put("ОК — показать или скрыть приложение на полке",
                "OK — show or hide the app on the shelf");
        EN.put("▲▼ — порядок, переключатель — показывать приложение на полке",
                "▲▼ — reorder, switch — show the app on the shelf");
        EN.put("Москва", "Moscow");
        EN.put("Главный экран", "Home screen");
        EN.put("Приложения и полки", "Apps & shelves");
        EN.put("Метаданные и сеть", "Metadata & network");
        EN.put("Система", "System");
        EN.put("Фон, шапка, тема, постеры", "Backdrop, header, theme, posters");
        EN.put("Порядок приложений, история, избранное", "App order, history, favourites");
        EN.put("Нажатие ОК и быстрые действия", "OK action and long-press menu");
        EN.put("TMDB, рейтинги, прокси, кеш", "TMDB, ratings, proxy, cache");
        EN.put("Убранные фильмы и сериалы", "Hidden movies and series");
        EN.put("Главный экран ТВ, обновления, о приложении", "Default launcher, updates, about");
        EN.put("Фоновый кадр фильма", "Backdrop artwork");
        EN.put("Затемнение фона", "Backdrop dimming");
        EN.put("Слабое", "Low");
        EN.put("Среднее", "Medium");
        EN.put("Сильное", "High");
        EN.put("Шапка и погода", "Header & weather");
        EN.put("Погода в шапке", "Weather in header");
        EN.put("Поля погоды", "Weather fields");
        EN.put("Условия и осадки", "Conditions & precipitation");
        EN.put("Ощущается как", "Feels like");
        EN.put("Влажность", "Humidity");
        EN.put("Давление", "Pressure");
        EN.put("все", "all");
        EN.put("только температура", "temperature only");
        EN.put("Кнопка «ТВ и входы»", "«TV & inputs» button");
        EN.put("Авто", "Auto");
        EN.put("Всегда", "Always");
        EN.put("Скрыть", "Hide");
        EN.put("Панель описания справа", "Right details panel");
        EN.put("Жанры в панели описания", "Genres in details panel");
        EN.put("Жанры на странице фильма", "Genres on title page");
        EN.put("Боевик", "Action");
        EN.put("Приключения", "Adventure");
        EN.put("Мультфильм", "Animation");
        EN.put("Комедия", "Comedy");
        EN.put("Криминал", "Crime");
        EN.put("Документальный", "Documentary");
        EN.put("Драма", "Drama");
        EN.put("Семейный", "Family");
        EN.put("Фэнтези", "Fantasy");
        EN.put("Исторический", "History");
        EN.put("Ужасы", "Horror");
        EN.put("Музыка", "Music");
        EN.put("Детектив", "Mystery");
        EN.put("Мелодрама", "Romance");
        EN.put("Фантастика", "Sci-Fi");
        EN.put("Телефильм", "TV Movie");
        EN.put("Триллер", "Thriller");
        EN.put("Военный", "War");
        EN.put("Вестерн", "Western");
        EN.put("Боевик и приключения", "Action & Adventure");
        EN.put("Детский", "Kids");
        EN.put("Новости", "News");
        EN.put("Реалити-шоу", "Reality");
        EN.put("Фантастика и фэнтези", "Sci-Fi & Fantasy");
        EN.put("Мыльная опера", "Soap");
        EN.put("Ток-шоу", "Talk");
        EN.put("Война и политика", "War & Politics");
        EN.put("Полка приложений", "Apps row");
        EN.put("Полки контента", "Content shelves");
        EN.put("«Избранное»", "«Favourites»");
        EN.put("Сначала показывать", "Show first");
        EN.put("Сортировка карточек", "Sort cards");
        EN.put("Сортировка приложений", "App sorting");
        EN.put("По имени", "By name");
        EN.put("По частоте запуска", "Most used");
        EN.put("Вручную", "Manual");
        EN.put("TMDB и прокси", "TMDB & proxy");
        EN.put("Рейтинги", "Ratings");
        EN.put("Кеш", "Cache");
        EN.put("Лимит кеша картинок", "Image cache limit");
        EN.put("Кеш описаний", "Descriptions cache");
        EN.put("Очистить кеш описаний?", "Clear descriptions cache?");
        EN.put("Описания и метаданные TMDB загрузятся заново", "TMDB descriptions and metadata will be fetched again");
        EN.put("пусто", "empty");
        EN.put("Москва", "Moscow");
        EN.put("туман", "fog");
        EN.put("морось", "drizzle");
        EN.put("дождь", "rain");
        EN.put("мокрый снег", "sleet");
        EN.put("снег", "snow");
        EN.put("град", "hail");
        EN.put("гроза", "thunderstorm");
        EN.put("осадки", "precip");
        EN.put("без осадков", "no precipitation");
        EN.put("ясно", "clear");
        EN.put("малооблачно", "partly cloudy");
        EN.put("облачно", "cloudy");
        EN.put("пасмурно", "overcast");
        EN.put("небольшой дождь", "light rain");
        EN.put("сильный дождь", "heavy rain");
        EN.put("небольшой снег", "light snow");
        EN.put("снегопад", "heavy snow");
        EN.put("Ощущается", "Feels like");
        EN.put("Ветер", "Wind");
        EN.put("м/с", "m/s");
        EN.put("С", "N");
        EN.put("СВ", "NE");
        EN.put("В", "E");
        EN.put("ЮВ", "SE");
        EN.put("Ю", "S");
        EN.put("ЮЗ", "SW");
        EN.put("З", "W");
        EN.put("СЗ", "NW");
        EN.put("мм", "mm");
        EN.put("Источник погоды", "Weather provider");
        EN.put("Яндекс Погода", "Yandex Weather");
        EN.put("Ключ Яндекс Погоды", "Yandex Weather key");
        EN.put("Ключ API Яндекс Погоды", "Yandex Weather API key");
        EN.put("Для точной погоды в РФ (X-Yandex-Weather-Key). Без ключа работает Yr.no / Open-Meteo",
                "For accurate weather in Russia (X-Yandex-Weather-Key). Without a key uses Yr.no / Open-Meteo");
        EN.put("задан", "set");
        EN.put("уже выбран", "already set");
        EN.put("не выбран", "not set");
        EN.put("сейчас: ", "current: ");
        EN.put("Уже установлен главным экраном", "Already set as default home screen");
        EN.put("Нажмите «Удалить настройки по умолчанию», затем кнопку «Домой»",
                "Tap «Clear defaults», then press Home");
        EN.put("↑ — прокрутить список изменений", "↑ — scroll changelog");
        EN.put("GitHub", "GitHub");
        EN.put("Plex", "Plex");
        EN.put("Аналоговый видеовход", "Analog video input");
        EN.put("Внешний источник сигнала", "External signal source");
        EN.put("Выбрать", "Select");
        EN.put("Другой вход", "Other input");
        EN.put("Ключ OMDb", "OMDb key");
        EN.put("МБ", "MB");
        EN.put("Найдена новая версия: ", "New version available: ");
        EN.put("Не удалось открыть ТВ-каналы", "Failed to open TV channels");
        EN.put("Не удалось открыть источник. Попробуйте ещё раз.", "Failed to open input. Please try again.");
        EN.put("Нет активного устройства", "No active device");
        EN.put("Нет сигнала", "No signal");
        EN.put("Подключение к ", "Connection to ");
        EN.put("Проверьте кабель и включите подключённое устройство", "Check the cable and turn on the connected device");
        EN.put("ТВ-каналы", "TV channels");
        EN.put("Телевизор не сообщил ни одного доступного входа", "The TV did not report any available inputs");
        EN.put("Установить", "Install");
        EN.put("Установленная версия: ", "Installed version: ");
        EN.put("Устройство подключено", "Device connected");
        EN.put("Эфирное и кабельное ТВ", "Broadcast and cable TV");
        EN.put("в режиме ожидания", "standby");
        EN.put("нет активного устройства", "no active device");
        EN.put("подключено", "connected");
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
        AR.put("Пульт", "جهاز التحكم");
        AR.put("Метаданные", "البيانات الوصفية");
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
        AR.put("Поиск", "بحث");
        AR.put("Кнопка «Поиск» в шапке", "زر البحث في الشريط العلوي");
        AR.put("Введите запрос", "اكتب للبحث");
        AR.put("Пробел", "مسافة");
        AR.put("Ничего не найдено", "لا نتائج");
        AR.put("Искать через Google", "ابحث في Google");
        AR.put("Искать в ", "ابحث في ");
        AR.put("Смотреть в ", "شاهد في ");
        AR.put("Смотреть", "شاهد");
        AR.put("Область поиска", "نطاق البحث");
        AR.put("Только локальный", "محلي فقط");
        AR.put("Локальный + глобальный", "محلي + عام");
        AR.put("Только глобальный", "عام فقط");
        AR.put("Фон поиска", "خلفية البحث");
        AR.put("Добавлять год в поиск", "إضافة السنة إلى البحث");
        AR.put("не подключён", "غير متصل");
        AR.put("подключён", "متصل");
        AR.put("Вход в Plex", "تسجيل الدخول إلى Plex");
        AR.put("Создаю код входа…", "إنشاء رمز الدخول…");
        AR.put("Жду подтверждения…", "بانتظار التأكيد…");
        AR.put("Откройте plex.tv/link на телефоне или компьютере и введите код.", "افتح plex.tv/link على الهاتف أو الكمبيوتر وأدخل الرمز.");
        AR.put("Не удалось создать код. Проверьте интернет.", "تعذّر إنشاء الرمز. تحقق من الاتصال.");
        AR.put("Код истёк. Попробуйте ещё раз.", "انتهت صلاحية الرمز. حاول مرة أخرى.");
        AR.put("Plex подключён", "تم الاتصال بـ Plex");
        AR.put("Запретные приложения", "التطبيقات المحظورة");
        AR.put("Приложения в поиске", "التطبيقات في البحث");
        AR.put("все", "الكل");
        AR.put("скрыто: ", "مخفي: ");
        AR.put("Поиск…", "جارٍ البحث…");
        AR.put("Не удалось распознать речь", "تعذّر التعرّف على الصوت");
        AR.put("Нет разрешения на микрофон", "تم رفض إذن الميكروفون");
        AR.put("Разрешите доступ к микрофону в настройках приложения", "اسمح بالوصول إلى الميكروفون من إعدادات التطبيق");
        AR.put("Область поиска, «Где смотреть», Plex", "نطاق البحث و«أين تشاهد» وPlex");
        AR.put("Тёмный", "داكن");
        AR.put("Как на главном", "مثل الرئيسية");
        AR.put("История и избранное", "السجل والمفضلة");
        AR.put("Глобальный поиск", "البحث العام");
        AR.put("Слушаю…", "أستمع…");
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
        AR.put("Приложения", "التطبيقات");
        AR.put("Все приложения", "كل التطبيقات");
        AR.put("Приложений не найдено", "لم يتم العثور على تطبيقات");
        AR.put("ТВ и входы", "التلفزيون والمداخل");
        AR.put("Настройки ТВ", "إعدادات التلفزيون");
        AR.put("Продолжить просмотр в ", "متابعة المشاهدة في ");
        AR.put("Избранное из ", "المفضلة من ");
        AR.put("Переместить", "نقل");
        AR.put("Скрыть с полки", "إخفاء من الرف");
        AR.put("Открыть", "فتح");
        AR.put("Добавить на полку", "إضافة إلى الرف");
        AR.put("Удалить", "إلغاء التثبيت");
        AR.put("Добавлено на полку", "تمت الإضافة إلى الرف");
        AR.put("Не удалось открыть", "تعذر الفتح");
        AR.put("Входы и сигналы ТВ", "مداخل ومصادر التلفزيون");
        AR.put("Выберите источник сигнала или ТВ-каналы", "اختر مصدر الإشارة أو قنوات التلفزيون");
        AR.put("← → ↑ ↓  Выбор   •   OK  Включить   •   Назад  Закрыть",
                "← → ↑ ↓  اختيار   •   OK  تشغيل   •   رجوع  إغلاق");
        AR.put("ОК — открыть   •   Долгое ОК — меню   •   Назад — закрыть",
                "OK — فتح   •   ضغط مطوّل OK — القائمة   •   رجوع — إغلاق");
        AR.put("Входов не найдено", "لم يتم العثور على مداخل");
        AR.put("Открыть приложения", "فتح التطبيقات");
        AR.put("Системные настройки", "إعدادات النظام");
        AR.put("Не удалось загрузить историю просмотра", "تعذر تحميل سجل المشاهدة");
        AR.put("Продолжить просмотр · осталось ", "متابعة المشاهدة · المتبقي ");
        AR.put(" мин", " د");
        AR.put("Фон", "الخلفية");
        AR.put("Обои", "خلفية الشاشة");
        AR.put("выбраны", "محددة");
        AR.put("нет", "لا شيء");
        AR.put("Убрать обои", "إزالة الخلفية");
        AR.put("Не удалось открыть выбор файла", "تعذر فتح منتقي الملفات");
        AR.put("Обои сохранены", "تم حفظ الخلفية");
        AR.put("Фон по умолчанию", "الخلفية الافتراضية");
        AR.put("Фон экрана", "خلفية الشاشة");
        AR.put("Своя картинка", "صورة مخصصة");
        AR.put("Фон полки приложений", "خلفية صف التطبيقات");
        AR.put("Стандартный фон", "الخلفية القياسية");
        AR.put("Кадр первого фильма", "خلفية الفيلم الأول");
        AR.put("Случайный кадр приложения", "خلفية عشوائية للتطبيق");
        AR.put("Фото дня (Bing)", "صورة اليوم (Bing)");
        AR.put("Кадры из кино", "لقطات أفلام");
        AR.put("Природа", "طبيعة");
        AR.put("Космос", "فضاء");
        AR.put("Ночной город", "مدينة ليلية");
        AR.put("Горы", "جبال");
        AR.put("Океан", "محيط");
        AR.put("Минимализм", "تبسيط");
        AR.put("Нет (тёмный)", "بدون (داكن)");
        AR.put("Обновить фон", "تحديث الخلفية");
        AR.put("новая картинка", "صورة جديدة");
        AR.put("Загрузка…", "جارٍ التحميل…");
        AR.put("Фон обновлён", "تم تحديث الخلفية");
        AR.put("Не удалось загрузить фон", "تعذر تحميل الخلفية");
        AR.put("Не удалось сохранить", "تعذر الحفظ");
        AR.put("Погода", "الطقس");
        AR.put("Город", "المدينة");
        AR.put("по сети", "عبر الشبكة");
        AR.put("Город сохранён", "تم حفظ المدينة");
        AR.put("Город не найден", "لم يتم العثور على المدينة");
        AR.put("Город для погоды", "مدينة الطقس");
        AR.put("Пусто — определяется по сети", "فارغ — يتم التحديد عبر الشبكة");
        AR.put("Сделать главным экраном", "تعيين كشاشة رئيسية");
        AR.put("Откройте «Настройки ТВ → Приложения → Главный экран»",
                "افتح إعدادات التلفزيون ← التطبيقات ← الشاشة الرئيسية");
        AR.put("Приложения на полке", "التطبيقات على الرف");
        AR.put("Порядок приложений", "ترتيب التطبيقات");
        AR.put("ОК — взять приложение, ▲▼ — двигать, ОК — готово",
                "OK — اختر التطبيق، ▲▼ — حرّك، OK — تم");
        AR.put("ОК — показать или скрыть приложение на полке",
                "OK — إظهار أو إخفاء التطبيق على الرف");
        AR.put("▲▼ — порядок, переключатель — показывать приложение на полке",
                "▲▼ — للترتيب، والمفتاح — لإظهار التطبيق على الرف");
        AR.put("Москва", "موسكو");
        AR.put("Главный экран", "الشاشة الرئيسية");
        AR.put("Приложения и полки", "التطبيقات والرفوف");
        AR.put("Метаданные и сеть", "البيانات والشبكة");
        AR.put("Система", "النظام");
        AR.put("Фон, шапка, тема, постеры", "الخلفية، الشريط العلوي، السمة، الملصقات");
        AR.put("Порядок приложений, история, избранное", "ترتيب التطبيقات، السجل، المفضلة");
        AR.put("Нажатие ОК и быстрые действия", "زر OK والقائمة السريعة");
        AR.put("TMDB, рейтинги, прокси, кеш", "TMDB، التقييمات، البروكسي، الذاكرة");
        AR.put("Убранные фильмы и сериалы", "الأفلام والمسلسلات المخفية");
        AR.put("Главный экран ТВ, обновления, о приложении", "الشاشة الافتراضية، التحديثات، حول التطبيق");
        AR.put("Фоновый кадр фильма", "خلفية العمل المعروض");
        AR.put("Затемнение фона", "تعتيم الخلفية");
        AR.put("Слабое", "خفيف");
        AR.put("Среднее", "متوسط");
        AR.put("Сильное", "قوي");
        AR.put("Шапка и погода", "الشريط العلوي والطقس");
        AR.put("Погода в шапке", "الطقس في الشريط العلوي");
        AR.put("Поля погоды", "حقول الطقس");
        AR.put("Условия и осадки", "الحالة والهطول");
        AR.put("Ощущается как", "الإحساس الحراري");
        AR.put("Влажность", "الرطوبة");
        AR.put("Давление", "الضغط");
        AR.put("все", "الكل");
        AR.put("только температура", "درجة الحرارة فقط");
        AR.put("Кнопка «ТВ и входы»", "زر «التلفزيون والمداخل»");
        AR.put("Авто", "تلقائي");
        AR.put("Всегда", "دائماً");
        AR.put("Скрыть", "إخفاء");
        AR.put("Панель описания справа", "لوحة التفاصيل الجانبية");
        AR.put("Жанры в панели описания", "التصنيفات في لوحة التفاصيل");
        AR.put("Жанры на странице фильма", "التصنيفات في صفحة الفيلم");
        AR.put("Боевик", "أكشن");
        AR.put("Приключения", "مغامرة");
        AR.put("Мультфильм", "رسوم متحركة");
        AR.put("Комедия", "كوميديا");
        AR.put("Криминал", "جريمة");
        AR.put("Документальный", "وثائقي");
        AR.put("Драма", "دراما");
        AR.put("Семейный", "عائلي");
        AR.put("Фэнтези", "فانتازيا");
        AR.put("Исторический", "تاريخي");
        AR.put("Ужасы", "رعب");
        AR.put("Музыка", "موسيقى");
        AR.put("Детектив", "غموض");
        AR.put("Мелодрама", "رومانسي");
        AR.put("Фантастика", "خيال علمي");
        AR.put("Телефильм", "فيلم تلفزيوني");
        AR.put("Триллер", "إثارة");
        AR.put("Военный", "حرب");
        AR.put("Вестерн", "غربي");
        AR.put("Боевик и приключения", "أكشن ومغامرة");
        AR.put("Детский", "أطفال");
        AR.put("Новости", "أخبار");
        AR.put("Реалити-шоу", "واقع");
        AR.put("Фантастика и фэнтези", "خيال علمي وفانتازيا");
        AR.put("Мыльная опера", "مسلسل طويل");
        AR.put("Ток-шоу", "برنامج حواري");
        AR.put("Война и политика", "حرب وسياسة");
        AR.put("Полка приложений", "شريط التطبيقات");
        AR.put("Полки контента", "رفوف المحتوى");
        AR.put("«Избранное»", "«المفضلة»");
        AR.put("Сначала показывать", "إظهار أولاً");
        AR.put("Сортировка карточек", "ترتيب البطاقات");
        AR.put("Сортировка приложений", "ترتيب التطبيقات");
        AR.put("По имени", "بالاسم");
        AR.put("По частоте запуска", "الأكثر استخداماً");
        AR.put("Вручную", "يدوي");
        AR.put("TMDB и прокси", "TMDB والبروكسي");
        AR.put("Рейтинги", "التقييمات");
        AR.put("Кеш", "الذاكرة المؤقتة");
        AR.put("Лимит кеша картинок", "حد ذاكرة الصور");
        AR.put("Кеш описаний", "ذاكرة الأوصاف");
        AR.put("Очистить кеш описаний?", "مسح ذاكرة الأوصاف؟");
        AR.put("Описания и метаданные TMDB загрузятся заново", "سيتم تحميل الأوصاف وبيانات TMDB من جديد");
        AR.put("пусто", "فارغة");
        AR.put("туман", "ضباب");
        AR.put("морось", "رذاذ");
        AR.put("дождь", "مطر");
        AR.put("мокрый снег", "مطر متجمد");
        AR.put("снег", "ثلج");
        AR.put("град", "بَرَد");
        AR.put("гроза", "عاصفة رعدية");
        AR.put("осадки", "هطول");
        AR.put("без осадков", "دون أمطار");
        AR.put("ясно", "صافٍ");
        AR.put("малооблачно", "غائم جزئيًا");
        AR.put("облачно", "غائم");
        AR.put("пасмурно", "ملبّد بالغيوم");
        AR.put("небольшой дождь", "مطر خفيف");
        AR.put("сильный дождь", "مطر غزير");
        AR.put("небольшой снег", "ثلج خفيف");
        AR.put("снегопад", "ثلوج كثيفة");
        AR.put("Ощущается", "يُشعر كأنه");
        AR.put("Ветер", "الرياح");
        AR.put("м/с", "م/ث");
        AR.put("С", "ش");
        AR.put("СВ", "ش.ش");
        AR.put("В", "شر");
        AR.put("ЮВ", "ج.ش");
        AR.put("Ю", "ج");
        AR.put("ЮЗ", "ج.غ");
        AR.put("З", "غ");
        AR.put("СЗ", "ش.غ");
        AR.put("мм", "مم");
        AR.put("Источник погоды", "مزود الطقس");
        AR.put("Яндекс Погода", "طقس ياندكس");
        AR.put("Ключ Яндекс Погоды", "مفتاح طقس ياندكس");
        AR.put("Ключ API Яндекс Погоды", "مفتاح Yandex Weather API");
        AR.put("Для точной погоды в РФ (X-Yandex-Weather-Key). Без ключа работает Yr.no / Open-Meteo",
                "لدقة الطقس في روسيا (X-Yandex-Weather-Key). بدون مفتاح يعمل Yr.no / Open-Meteo");
        AR.put("задан", "محدد");
        AR.put("уже выбран", "مُعيَّن بالفعل");
        AR.put("не выбран", "غير محدد");
        AR.put("сейчас: ", "الحالي: ");
        AR.put("Уже установлен главным экраном", "مُعيَّن بالفعل كشاشة رئيسية");
        AR.put("Нажмите «Удалить настройки по умолчанию», затем кнопку «Домой»",
                "اضغط «مسح الإعدادات الافتراضية» ثم زر الرئيسية");
        AR.put("↑ — прокрутить список изменений", "↑ — تمرير سجل التغييرات");
        AR.put("GitHub", "GitHub");
        AR.put("Plex", "Plex");
        AR.put("Аналоговый видеовход", "مدخل فيديو تناظري");
        AR.put("Внешний источник сигнала", "مصدر إشارة خارجي");
        AR.put("Выбрать", "اختيار");
        AR.put("Другой вход", "مدخل آخر");
        AR.put("Ключ OMDb", "مفتاح OMDb");
        AR.put("МБ", "ميجابايت");
        AR.put("Найдена новая версия: ", "يتوفر إصدار جديد: ");
        AR.put("Не удалось открыть ТВ-каналы", "تعذّر فتح قنوات التلفاز");
        AR.put("Не удалось открыть источник. Попробуйте ещё раз.", "تعذّر فتح المصدر. حاول مرة أخرى.");
        AR.put("Нет активного устройства", "لا يوجد جهاز نشط");
        AR.put("Нет сигнала", "لا توجد إشارة");
        AR.put("Подключение к ", "الاتصال بـ ");
        AR.put("Проверьте кабель и включите подключённое устройство", "تحقق من الكابل وشغّل الجهاز المتصل");
        AR.put("ТВ-каналы", "قنوات التلفاز");
        AR.put("Телевизор не сообщил ни одного доступного входа", "لم يبلّغ التلفاز عن أي مداخل متاحة");
        AR.put("Установить", "تثبيت");
        AR.put("Установленная версия: ", "الإصدار المثبت: ");
        AR.put("Устройство подключено", "تم توصيل الجهاز");
        AR.put("Эфирное и кабельное ТВ", "البث الأرضي والكابل");
        AR.put("в режиме ожидания", "في وضع الاستعداد");
        AR.put("нет активного устройства", "لا يوجد جهاز نشط");
        AR.put("подключено", "متصل");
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

    static String timeLeft(long leftMin, long totalMin) {
        return duration(leftMin) + of(" из ") + duration(totalMin);
    }

    private static String duration(long minutes) {
        long h = minutes / 60;
        long m = minutes % 60;
        if (isArabic()) {
            if (h == 0) return m + " د";
            return m == 0 ? h + " س" : h + " س " + m + " د";
        }
        if (!isRussian()) {
            if (h == 0) return m + " min";
            return m == 0 ? h + " h" : h + " h " + m + " min";
        }
        if (h == 0) return m + " мин";
        return m == 0 ? h + " ч" : h + " ч " + m + " мин";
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

    static String cacheSizeBytes(long bytes, int limitMb) {
        if (bytes <= 0) return cacheSize(0, limitMb);
        double mb = bytes / (1024.0 * 1024.0);
        if (mb < 10.0) {
            String val = String.format(java.util.Locale.US, "%.1f", Math.max(0.1, mb));
            if (isRussian()) return val + " МБ из " + limitMb + " МБ";
            if (isArabic()) return val + " ميجابايت من " + limitMb + " ميجابايت";
            return val + " MB of " + limitMb + " MB";
        }
        return cacheSize(Math.round(mb), limitMb);
    }

    static String metaCacheSize(long bytes, int files) {
        if (files <= 0 || bytes <= 0) return of("пусто");
        if (bytes < 1024L * 1024L) {
            long kb = Math.max(1, Math.round(bytes / 1024.0));
            if (isRussian()) return files + " · " + kb + " КБ";
            if (isArabic()) return files + " · " + kb + " كيلوبايت";
            return files + " · " + kb + " KB";
        }
        double mb = bytes / (1024.0 * 1024.0);
        String val = mb < 10.0
                ? String.format(java.util.Locale.US, "%.1f", mb)
                : String.valueOf(Math.round(mb));
        if (isRussian()) return files + " · " + val + " МБ";
        if (isArabic()) return files + " · " + val + " ميجابايت";
        return files + " · " + val + " MB";
    }
}
