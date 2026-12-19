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
