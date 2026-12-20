# MIRA TV Launcher 1.2.1 — implementation status

The code and CI workflow have been extended; APKs are retained as Actions artifacts even if Releases publishing is denied, but the physical Xiaomi TV is not accessible to the developer. CI results are authoritative for build status; do not claim a tested device installation before performing one.

| Feature | Status / limitation |
|---|---|
| Native Kotlin / Compose TV / SDK 35, target 34 | Code implemented; CI required |
| Home / overlay only / combined | User chooses mode and system default; no launcher is disabled |
| App discovery, pinning, order, four layouts, folders and reversible hiding | Implemented; TV focus testing pending |
| Remote keys | Protected key pass-through, calibrated mappings, single/long/double, application picker, local/global diagnostics; device key availability pending |
| Floating overlay | Reactive Compose state, tabs, Arabic layout, favorites and input lists, volume polling only while visible; DRM/focus testing pending |
| Quick & home ordering/hiding | Implemented |
| Themes, font importing, sizing, opacity, title styles | Implemented; TV file picker availability varies |
| Shared, per-section, panoramic, rotating backgrounds | Implemented with SAF and image cropping, blur and palette extraction; visual verification pending |
| JSON backup | Document picker and limit/validation; image/font permissions may require reselecting files after transfer |
| HDMI | Discover with TV Input Framework; direct launch attempt then system chooser; firmware-dependent |
| Brightness, Dolby, HDR, power timer | Opens corresponding system pages where available; no privileged controls |
| Storage | Reads supported statistics; no automatic app-data/system deletion |
| Weather | Not included (requires reliable provider/location permission); no fake data |
| Input events and overlay over every app | Requires actual TV verification; firmware or protected content may limit this |
| Production signing | Not configured; CI debug certificate for test builds |

## 1.4.0
- Home: single horizontal app row or grid/cards/list; favorites stay in one row, adopting the selected style. Separate card/button/widget opacity; optional icon-only cards and round/square focus; compact circular header controls; 12/24-hour clock.
- Inputs: sliders support touch and remote left/right; overlay volume and dimmer use sliders.
- Sports: league/competition directory and league team selection (TheSportsDB free coverage); national team search and provider badges where supplied.
- Prayer: manual locality or explicit approximate IP-city lookup; timezone-aware countdown/progress across midnight. Weather moves to header, independent city and °C/°F, long-press settings.
- Sources: NASA EPIC remains. Pixabay/Pexels use user-provided API keys stored locally outside backups. Bing, Pikwizard, Life of Pix and Google Photos provide browser/system image import, not unsupported automatic downloads. The cloud picker depends on the device/provider. Older source identifiers remain for migration of saved images and are not selectable.
- Experimental app channels: opt-in, read-only preview provider query subject to Android TV OEM permissions and apps publishing channels; no promise of Google TV account recommendations or YouTube private data.

## 1.5.0
- Separate arrangement (grid, horizontal row, list) from artwork (TV card/banner or standard icon). Adjustable icon size, card width/height, square/round focus, one-row favorites.
- In-place manual reorder for Apps, Favorites, folders and app manager. Arrow navigation, animated placement, picked-tile lift, cancel on Back, commit on OK, scroll selection into view; recently used stays chronological.
- Search compacted to an icon; expanding shows the field and closing clears its filter (including sports search).
- Short wallpaper press advances current local rotation, requests next supported provider image, or cycles saved imports for manual sources. Long press alone opens the menu.
- Legacy per-section and panoramic modes migrate to shared wallpaper. Dark navigation sidebar and lighter option pane follow Arabic/English direction.

## 1.6.0 — Keyless sources, current-season team rosters, pinned favorites
- Direct wallpaper sources: Bing personal-use wallpaper feed (only entries with wallpaper permission), NASA EPIC, NASA Images, Wikimedia Commons, Openverse, Art Institute of Chicago and The Met. None require an API key. Legacy source enums/locally saved assets retained for migration only; no manual external download workflow in source selection.
- Source selection immediately fetches a background; interval persists, recomputes from last successful download on launcher resume, and does not overwrite local wallpaper settings if changed mid-request. Foreground only. Previous image stays visible during errors. Source/credit visible.
- OpenFootball CC0 current-season rosters and fixture fallback for nine supported competitions, backed by verified 2026/27 (Brazil 2026) roster snapshot only. TheSportsDB provides remaining data and artwork, with free limits and optional user sports key. Missing teams now selectable; coverage outside the nine competitions not guaranteed.
- Favorites pinned above the vertical grid and retain their horizontal scrolling, independently of the search filter. Hide/show toggle retained.
- Added tests for source/interval migration, snapshot roster counts/IDs, time conversion, independent pinned sections. CI public connectivity probes are informational and not a promise of provider uptime.

## 1.6.1 — Expanded keyless wallpaper sources (11 direct sources)
- Added four more free, account-free, keyless direct wallpaper providers: **Picsum Photos** (landscape 1920×1080), **Wikimedia Picture of the Day** (dated archive stepping in order), **Cleveland Museum of Art** (CC0 public domain landscape artworks), and **Library of Congress** (items explicitly labeled "No known restrictions").
- Enforced HTTPS-only CDN allowlists, landscape filtering, author/license credit preservation, and export allowlist updates. Added unit tests and non-blocking CI connectivity probes in `ci/probe-feeds.py`.

## 1.6.2 — Persistent default launcher & reboot recovery
- Added direct `RoleManager.ROLE_HOME` request flow, live default launcher status check (`PackageManager.resolveActivity`), and `launchHomeOnBoot` toggle mirrored synchronously to `SharedPreferences` for `BootReceiver`.
- Extended `BootReceiver` and `AndroidManifest.xml` to handle `QUICKBOOT_POWERON` and safely reopen MIRA after reboot/power-off when enabled by the user (skipped in `OVERLAY_ONLY` mode; never disables stock Google TV). Documented persistent non-root ADB role commands in `ADB_GUIDE.md`.

## 1.6.3 — Built-in El Messiri font & Home search alignment
- Bundled open-source **El Messiri** (`Regular` & `Bold`, SIL OFL 1.1) inside `res/font/` with a new `BundledFont` selector in **Settings → Appearance & language → Brand & fonts** alongside local `.ttf`/`.otf` importing for user-licensed fonts.
- Aligned Home `ExpandableSearchField` to the end edge so the collapsed Search icon sits directly next to the layout view button.

## 1.6.4 — Expanded built-in Arabic fonts (5 open-source families)
- Added static `Regular` & `Bold` TrueType fonts (all SIL OFL 1.1, Arabic + Latin coverage, ~1.28 MB total) for **Cairo**, **Tajawal**, **Almarai**, and **IBM Plex Sans Arabic** alongside **El Messiri** in `res/font/` and `BundledFont`.
- Left **Dubai** out of the repository because it uses a proprietary EULA restricting redistribution; users can import their own licensed `.ttf`/`.otf` copy via the Settings font importer.

## 1.6.5 — Google Photos picker & saved photo cycling
- Exposed **Google Photos** directly in **Settings → Wallpapers** and the **Online wallpapers** popup using Android Photo Picker (`PickVisualMedia` / `PickMultipleVisualMedia` up to 20 photos) with automatic fallback to the document picker (`OpenDocument` / `OpenMultipleDocuments`) on TV ROMs without the system Photo Picker.
- Added an **Open Google Photos** shortcut launching `com.google.android.apps.photos` when installed or `https://photos.google.com/` otherwise.
- Copied selected images into internal app storage with display-name preservation so wallpapers persist across reboots, and enabled short-press wallpaper cycling through saved Google Photos. Note: automatic background OAuth cloud syncing is not included because Google deprecated broad Library API read access in favor of user-initiated Picker sessions requiring an OAuth client ID.

## 1.6.6 — Ambient screensaver & contrast-inverted theme fix
- Added full-screen **MiraScreensaver** with Ken Burns photo slideshows (online, Google Photos, or rotating wallpapers) and four animated Compose `Canvas` effects (**Aurora**, **Cosmic Stars**, **Floating Orbs**, **Color Mesh**), subtle anti-burn-in drift, and optional Android TV **DreamService** (`MiraDreamService`) registration.
- Displays a bottom RTL/LTR **news ticker bar**, **1–2 fixed rows of favorite team matches** directly above the ticker, **next prayer name + live countdown**, and a **large visual bottom-right clock** with **weather & date** underneath.
- Fixed dark-theme black text across the entire app and floating overlay by wrapping both `androidx.tv.material3.MaterialTheme` and `androidx.compose.material3.MaterialTheme`, providing `LocalContentColor` + luminance-based `contrastTextFor(...)` polarity helpers, moving all popups/dialogs inside `MiraFontTheme`, and adding explicit contrast colors to text fields, sliders, and list labels.



