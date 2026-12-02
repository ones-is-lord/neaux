# Neaux Branding / Icon Assets

## What I can use directly
- **Android launcher icons (source of truth)**: `app/src/main/res/drawable/ic_launcher_background.xml`, `ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`, wired by `app/src/main/res/mipmap-anydpi/ic_launcher.xml`.
- **SVG/vector masters**: best for me. I can read SVG paths and convert to Android VectorDrawable XML.
- **Raster PNG/WebP**: I can inspect file size/dimensions and place them in repo, but I cannot visually judge aesthetics like a human; use SVG/XML for icons you want me to wire precisely.

## What to give me

| Asset | Preferred format | Target |
|---|---|---|
| Adaptive icon foreground | SVG (108x108 canvas) | `res/drawable/ic_launcher_foreground.xml` |
| Adaptive icon background | SVG or solid/gradient spec | `res/drawable/ic_launcher_background.xml` |
| Monochrome icon | SVG (single-color silhouette) | `res/drawable/ic_launcher_monochrome.xml` |
| Wordmark/logo | SVG | `assets/brand/logo-*.svg`, docs/README |
| Store icon | PNG 512x512 | `fastlane/metadata/.../images/icon.png` |
| Feature graphic | PNG 1024x500 | `fastlane/metadata/.../images/featureGraphic.png` |
| Splash/wallpaper defaults | PNG/WebP 1080x2400 | `app/src/main/res/drawable-nodpi/` or assets |
| Fonts | OTF/TTF + license | `app/src/main/res/font/` + `docs/neaux/THIRD_PARTY.md` |

## Neaux visual direction
- Matrix-inspired: deep black/charcoal + neon green/cyan.
- Suggested palette: bg `#050805`, surface `#0B120D`, primary `#00FF41`, secondary `#00E5FF`, danger `#FF3B30`.
- Keep launcher icon simple; fine Matrix-rain detail disappears at small sizes.
- Adaptive icon safe zone: keep important content inside 66dp center of 108dp canvas.

## Handoff workflow
1. Drop files in `/sdcard/mr. Anderson/neaux/assets/brand/inbox/`.
2. Tell me which file maps to which asset.
3. I’ll convert/optimize, wire into Android resources, and update previews/docs.
