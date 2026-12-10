# TV History

[Русский](README.md) · **English** · [العربية](README.ar.md)

A small launcher-independent Android TV app that turns the system's **Continue watching** and
**Favourites** lists into a proper screen: real posters, descriptions, season and episode numbers,
and a title page that hands you over to the service instead of silently starting a video.

Made for boxes and TVs whose stock launcher either has no such rows or drowns them in promo
banners. Tested on an Android TV 9 box (Android 9, SDK 28).

![Continue watching and Favourites](docs/screenshots/history-en.png)

## What it does

- Reads the **TV provider** tables `watch_next_program` (Continue watching) and
  `preview_program` (Favourites) — the same data Google TV's own rows are built from.
- **Works without direct access to TMDB** — when the provider blocks `api.themoviedb.org` and
  `image.tmdb.org`, requests and pictures go through mirrors the way Lampa does it: `apitmdb.cub.red`,
  `imagetmdb.com` and its country mirrors, in turn until one answers.
- Fills in **posters, backdrops and descriptions from TMDB**, in the interface language, matched by
  title and, where possible, by media type: an entry shorter than 45 minutes is looked up as a
  series, so a cartoon "Луана" is not confused with the 1968 film of the same name.
- Shows **season and episode numbers** (`Season 1 · Episode 49`) on the card and on the title page.
- Drops rows published by uninstalled or disabled apps — otherwise you get dead tiles.
- Drops the adverts services slip into their favourites: Kinopoisk marks them with `ad_vendor`/`ad_type`
  in the deep link, and its section banners ("Новый раздел…") have no film id at all.
- Favourites come as **one row per app** — "Избранное · Кинопоиск", then "Избранное · Plex" — instead of
  one long mixed row, and **every** entry is shown: there is no card limit.
- De-duplicates by title and sorts by last-watched time.
- **Hold OK** on a card to hide it from your shelves (nothing is removed from the service — the TV
  provider only lets an app delete rows it published itself). A footer line shows how many are
  hidden and brings them all back.
- Opens a **title page** when you press a card, not the player: poster, year, type, TMDB rating,
  description, and a blurred backdrop taken from TMDB (or from the service's own still when TMDB
  has no match).

![Title page](docs/screenshots/title-page-en.png)

The whole interface is localised: Russian, English and Arabic, following the system language
(a Russian box gets Russian, an Arabic one gets Arabic laid out right to left, anything else gets
English). It can be switched in Settings → Display. The TMDB data follows the same choice, so titles,
descriptions and posters arrive in the selected language when TMDB has them.

![Settings in English](docs/screenshots/settings-en.png)

Favourites come as one shelf per app, and a held OK offers to take a title off the shelf:

![Favourites from every app](docs/screenshots/favourites-rows-en.png)
![Hold OK to hide](docs/screenshots/hide-dialog-en.png)

## The button

**«Перейти в Кинопоиск» / «Перейти в Plex»** always leads to that very title, using the service's own
deep link:

- Kinopoisk gets `kpatv://…?filmId=…` stripped of the episode id, so it opens the series page with
  its episodes instead of resuming one;
- Plex for Android TV has no page deep link at all (`plex://preplay`, bare `library/metadata`,
  `plex://library/…` end up in the player or on the home screen), so its own link is used as is —
  it starts the title from where you stopped.

## Settings

Everything lives behind the "Настройки" button in the top-right corner. A narrow panel slides in over
the shelves, leaving them visible on the left. Its first level is the list of sections; pressing one
opens its rows, and Back steps up to the list (a second Back closes the panel).

![Settings](docs/screenshots/settings-menu-en.png)
![A settings section](docs/screenshots/settings-section-en.png)

**Colour schemes.** "Display" has a theme row with six variants (teal, blue, violet, amber, green,
red). A theme changes the focus frame and the highlighted surfaces; the watched-progress bar keeps its
own colour so it never merges with the frame.

![Choosing a theme](docs/screenshots/settings-themes-en.png)

Pressing a row opens the list of its options with the current one ticked; the focus stays on that row
instead of jumping back to the top.

![Choosing an option](docs/screenshots/settings-options-en.png)

- **Display** — interface language (system / Russian / English / Arabic), colour scheme, poster size (small / medium / large), the app label, the season/episode
  line, each shelf on or off, and whether Kinopoisk's adverts are filtered out.
- **Shelves** — which shelves to show (every discovered shelf with a toggle), order of the shelves (by name / by number of titles / by recency / **manual**), where
  "Continue watching" goes, and the order inside a shelf.
- **Presses** — what OK on a card does (title page or straight into the service) and whether a held
  OK offers to hide.
- **TMDB and cache** — your own API key (empty means the one compiled in), the TMDB proxy
  (automatic / proxy only / off) with a "Data source" row showing the address that answered last,
  your own API and image addresses, the language of TMDB data
  (**the TV's own language by default**, or Russian/English), how long descriptions live, and the
  image cache with its used size and a clean-up button.
- **Hidden** — bring hidden titles back.

**Reordering shelves.** The `↑↓` button is not on screen by itself: press **left** on the first card
of a row and it slides in next to that row's title, already focused; move the focus away and it is
gone again. OK starts moving that shelf: it gets a highlighted frame, the usual up/down
navigation is suspended, ↑↓ swaps it with its neighbour (focus stays on it, the list scrolls to keep
it in view), OK or Back finishes and puts the focus back on the button. The order is saved after every
step, by shelf id, and restored on the next launch; the ends of the list simply ignore the arrow.

![The button appears on its own row](docs/screenshots/sort-button-en.png)
![Reordering a shelf](docs/screenshots/reorder-en.png)

## Updates

The app checks GitHub releases itself and, when a newer version exists, offers the update: it lists
what changed since the installed version and shows two buttons, Update and Cancel. Update downloads
the APK and hands it to the system installer, which asks for the usual confirmation.

![Update offered](docs/screenshots/update-offer.png)

The check can be turned off (About → "Check on start") or run by hand ("Check for updates"). Once,
Android asks to allow this app to install APKs; the app opens that switch for you.

## What's new

See [CHANGELOG.md](CHANGELOG.md) — written in plain language.

## Version and releases

[![Latest release](https://img.shields.io/github/v/release/korobcov/tvhistory)](https://github.com/korobcov/tvhistory/releases/latest)

The number is not repeated in the text: the badge above and the
[Releases](https://github.com/korobcov/tvhistory/releases/latest) page show the current one. The
build takes it from `build.sh` (`VERSION_NAME`, `VERSION_CODE`) and shows it in Settings → About.

![About](docs/screenshots/about-en.png)

Releases are built by GitHub Actions (`.github/workflows/release.yml`): tag a commit and the APK is
attached to the release.

```bash
git tag vX.Y.Z && git push origin vX.Y.Z   # builds and publishes the APK
./build.sh                                 # or build locally: out/app.apk
```

Release APKs are signed with the keystore from the secrets (`RELEASE_KEYSTORE_*`), so each build
installs over the previous one.

Optional secrets: `TMDB_KEY` (compiled in; without it the app asks for a key in its settings) and
`RELEASE_KEYSTORE_BASE64` / `RELEASE_KEYSTORE_PASS` / `RELEASE_KEY_ALIAS` / `RELEASE_KEY_PASS`
(without them the release is signed with a throwaway debug key, which breaks updates).

## Requirements

- Android 5.0+ (minSdk 21), an Android TV device with a TV provider.
- At least one app that actually publishes Watch Next or preview rows. Watch Next is written by
  Kinopoisk, Lampa and YouTube; favourites by Lampa, Kinopoisk, Plex and TorrServe. Checked on a real
  box: Lampa had 12 Watch Next rows and 79 favourites, TorrServe and Plex only favourites.
- A free **TMDB API key** to build.

## Build

No Gradle: `aapt2`, `javac`, `d8`, `zipalign` and `apksigner` are enough.

```bash
# 1. Point build.sh at your JDK and Android SDK (edit BT, PLATFORM, JAVA_HOME)
# 2. Provide the TMDB key: a file beside build.sh or an environment variable
echo YOUR_TMDB_V3_KEY > tmdb.key

./build.sh            # -> out/app.apk
```

`tmdb.key` and the generated `TmdbKey.java` are git-ignored: the key is compiled in, never committed.

## Install

The easy way, no computer needed:

1. Download the latest release: [Releases](https://github.com/korobcov/tvhistory/releases/latest)
   → `tvhistory-<version>.apk`.
2. Copy it to a USB flash drive (any drive formatted as FAT32 or exFAT will do).
3. Plug the drive into the TV box and open it with a file manager (Files, X-plore, or the box's own
   explorer). If there is none, install one from Google Play.
4. Run the APK and confirm the install. Android will ask to allow installs from unknown sources —
   allow it for the file manager.
5. On the first launch the app asks for access to TV listings — allow it.

After that the drive is not needed: the app installs new versions itself (see "Updates").

Over the network, from a computer:

```bash
adb connect <device-ip>:5555
adb install -r out/app.apk
# runtime permission: on screen, or from the shell
adb shell pm grant com.nsof.tvhistory android.permission.READ_TV_LISTINGS
```

If the device refuses a self-signed APK with `INSTALL_FAILED_VERIFICATION_FAILURE`, disable the
installer verifier for the moment of installing:

```bash
adb shell settings put global verifier_verify_adb_installs 0
adb install -r out/app.apk
adb shell settings put global verifier_verify_adb_installs 1
```

The app is a normal leanback-launcher app, so it shows up in any launcher; it does not try to be
the home screen.

## Layout notes

- A card tile is always 2:3, so the rows keep a steady rhythm. A poster of another shape (some are
  2:2.8 or 3:4) is shown whole over a blurred backdrop instead of being cropped.
- The title page's picture is sized by `adjustViewBounds`, so a horizontal still gets no grey bands
  above and below it.
- Buttons are custom views: a dark plate at rest, an accent-tinted fill with a matching outline on
  focus, and no scale-up — scaling got the outline clipped by its container. The stock TV buttons
  are almost invisible from a sofa.

## Known limitations

- Plex offers no deep link to an item page (see above).
- `episode_title` exists in the provider but the app does not use it, so only numbers
  are shown.
- TMDB data follows the interface language (Russian, English or Arabic); the language is chosen in
  Settings → TMDB and cache, so a box with no Arabic translation falls back to the English title.
- Caching: posters and backdrops are kept as JPEG files and TMDB answers as JSON (14 days), both in
  the app cache, up to 256 MB with oldest-first trimming — a cold start paints instantly instead of
  downloading a hundred images again.

## License

MIT — see [LICENSE](LICENSE).
