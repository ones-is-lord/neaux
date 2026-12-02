# Neaux Branding

## Palette

`NeauxTheme` is the source of truth.

| Token | Value | Use |
|---|---|---|
| `BG` | `#050805` | App background |
| `SURFACE` | `#0B120D` | Cards and bars |
| `SURFACE2` | `#101A13` | Secondary surfaces |
| `PRIMARY` | `#00FF41` | Matrix green, active controls |
| `PRIMARY_DIM` | `#00A82B` | Dim green |
| `SECONDARY` | `#00E5FF` | Cyan accents |
| `DANGER` | `#FF3B30` | Destructive actions |
| `WARN` | `#FFB000` | Warnings |
| `TEXT` | `#B8FFC6` | Primary text |
| `TEXT2` | `#78C98A` | Secondary text |
| `MUTED` | `#4E8A5C` | Disabled and metadata text |

`NeauxGridDrawable` paints the faint 24 dp grid behind the workstation and module screens. Panels use 2 dp corners
and one-pixel borders to keep the terminal look.

## Launcher icon

| Resource | Path |
|---|---|
| Adaptive icon | `app/src/main/res/mipmap-anydpi/ic_launcher.xml` |
| Background | `app/src/main/res/drawable/ic_launcher_background.xml` |
| Foreground | `app/src/main/res/drawable-nodpi/ic_launcher_foreground.png` |
| Monochrome | `app/src/main/res/drawable-nodpi/ic_launcher_monochrome.png` |

Source art:

- `assets/brand/neaux-icon-master.svg`
- `assets/brand/neaux-wordmark.svg`
- `assets/brand/neaux-icon-512.png`

The icon is generated from the supplied reference art. Keep important detail inside the adaptive-icon safe zone;
fine Matrix rain disappears at small sizes.

## Typography

Screens use the platform monospace face with bold labels and letter spacing for headers. No custom font is bundled,
so there is no font license to track.

## Strings

`app_name` is `Neaux`. Buddy remains in attribution, command names (`ssh buddy`), Linux paths (`/root/.buddy`) and
upstream log tags for compatibility. Do not rename those without a migration plan.
