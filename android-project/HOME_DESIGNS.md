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
