# Asset Drop Checklist

The launcher icon and wordmark are wired. To replace them, drop source art in `assets/brand/` with these names:

- `neaux-icon-master.svg` — 108x108 adaptive-icon canvas
- `neaux-wordmark.svg` — transparent wordmark
- `neaux-icon-512.png` — store icon

Wiring targets:

| Asset | Target |
|---|---|
| Adaptive icon | `app/src/main/res/mipmap-anydpi/ic_launcher.xml` |
| Foreground | `app/src/main/res/drawable-nodpi/ic_launcher_foreground.png` |
| Monochrome | `app/src/main/res/drawable-nodpi/ic_launcher_monochrome.png` |
| Background | `app/src/main/res/drawable/ic_launcher_background.xml` |

Keep important content inside the adaptive-icon safe zone. Fine Matrix-rain detail disappears at small sizes.
