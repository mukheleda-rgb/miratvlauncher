# MIRA TV home designs / تصاميم الشاشة الرئيسية

Settings → Cards & home → Home screen design. Classic remains the default for
existing and new installations. A/B/C are native Kotlin/Compose designs based
on the supplied reference, not HTML, WebView, or a launcher replacement.

- A: prominent clock, horizontal compact widgets and favorites/app rows.
- B: clock and existing full live widgets in a side panel, app grid, store shortcut.
- C: live prayer timeline, wide favorite/featured cards, compact app rows and widgets.

The existing theme, wallpaper, widget selection, app visibility, favorites,
folders, channels, context menus, remote mappings and overlay settings remain.
App arrangement overrides are stored per design; the original Classic
arrangement stays intact. The weather, prayer, football and news content
comes from the existing providers. No sample readings, scores, or Brent
prices are baked into the UI. The reference's Brent card has no existing
data provider, so it is not displayed as a live quote.

## Manual TV acceptance

1. Install standard APK only when its signer matches your installed version,
   otherwise use the separate compatibility build. Preserve your settings.
2. Open Settings → Cards & home. Select each design using D-pad and OK, return
   to Home. Verify the focus outline is visible and navigation remains reachable.
3. Open a real app, return, use long-press on a card, reorder a favorite, check
   app channels where supported. Test both Arabic RTL and English LTR.
4. Enable/disable widgets and test the timeline with your city, verify network
   failure displays an unavailable/loading state rather than sample data.
5. Switch the design and arrangement again; restart and verify persistence.
   Return to Classic and confirm its original layout/settings are preserved.
6. Test the remote overlay, settings, HDMI menu, wallpaper and screensaver.

CI builds debug, optimized release and compatibility APKs, runs JVM unit
tests, verifies certificates and tests installation/launch on Android 14.
A physical TV check is still necessary for OEM-specific remote behavior.

## 1.7.1 refinements

- Three additional native designs: D (Zen, central clock and small app dock),
  E (Hero, selected live installed app and navigation rail), F (Bento,
  an information mosaic with clock, real prayer/match data and app grid).
- Compact two-column previews in Settings. Header has smaller buttons and
  search/layout shortcuts; the app-count header was removed.
- Clock size, horizontal widget width and height are separate saved controls.
- Timeline favorite hero and smaller cards occupy separate full-span rows.
  App channel viewports reserve a fixed height before directional scrolling.
- Screensaver photo gallery is independent from the home gallery. Existing
  photo settings are copied once on migration. Cached photo files remain while
  either gallery references them; changing or clearing one view cannot change the other.

Manual follow-up: navigate every row with D-pad, including owners with and
without channels, and verify no height jump; select six designs and Classic,
change clock and widget dimensions, change screensaver photos separately,
restart, and confirm that clearing screensaver photos leaves home untouched.

## 1.7.2 device acceptance

- A: focus an app at the bottom and scroll vertically. The clock and widget row remain fixed.
- C: add at least six favorites. All favorites occupy one horizontal row, with a separate
  horizontally scrollable widget area alongside it; apps scroll below both.
- D: the clock remains above one horizontal strip of equal-size widgets including prayer and weather.
- E: focus a series of app cards. The smaller featured card follows the selected app. Enable
  Hero media preview in widget settings to see media artwork/title and supported controls.
  This is a media session preview, not a capture of another application's live video.
- F: clock, weather and prayer have equal-size cards in a row; last three apps remain in
  the footer. Launch four apps and return to Home after each; the footer shows the latest three.
- Enable Media controls in widget settings; grant optional Android notification access.
  Start a media app exposing a media session, return Home, and check play/pause and previous/next
  only when supported. Revoke access and verify a permission prompt rather than a crash.
- Confirm D-pad navigation in Arabic and English across pinned rows, app grid and footer.

## 1.7.4 independent screensaver sources

- Set Home to Bing and screensaver to NASA EPIC. Fetch a saver photo and preview;
  Home retains its original source, image and interval. Change Home again and repeat.
- Choose a different direct saver provider (all 11 Home providers are available) and
  verify its gallery and refresh interval are independent. Cached images remain available offline.
- Choose Google Photos, pick a few images using the available system picker, then
  preview. No Home images or settings should be overwritten. Switch back to Local & saved.
- With one cached image, "Photos + effects" alternates with effects; no image falls
  back to animation. Test both the in-app saver and Android Dream on a supported TV.

## 1.7.5 Hero dashboard and watch picks
- Hero: focus an app near the bottom. The featured card stays pinned and changes
  to the focused app; weather sits next to the clock. Turn media preview off:
  the actual featured card is centered. Try app icons and details hidden/beside/below.
- Storage figures are actual package data when Android Usage Access permits it;
  otherwise they are estimated installed APK bytes. Last use may be unknown.
- Hero sidebar: test Store, System, Bluetooth and Wi-Fi shortcuts using the remote.
- Recommendations: seven distinct titles where sources provide sufficient data;
  selected card changes every 2 minutes and batch refreshes after 2 hours
  while displayed. Next poster and title appear below. TVmaze and Wikidata
  (with open-license Commons images) require no key; TMDB read token is optional.
  Availability and free/paid watch options depend on regional provider metadata.
  Press and hold to copy the title, press once to open a confirmation menu.
  No video is embedded or played automatically. Enable the widget in other designs.
