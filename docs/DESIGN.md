# Design system

**Idea: the lights are on for you.** Home shows a town under the sky of the current hour. One window is lit for each
trusted contact. The picture carries real information and is drawn in code (`SkyView`), without image files.

## Rules

- **Red means emergency and nothing else**: the SOS button, a running alert, a failed text. Deleting uses the softer
  `error` color. An ended alert is green.
- **White text sits only on the top and middle sky colors.** `ContrastTest` checks every pair in both themes.
- **Nothing may delay an SOS.** Animations run beside the action, never before it. The alert screen opens without a
  transition.
- **No decoration that looks like data.** The location picture shows a state and the accuracy. It is not a map.

## Tokens

| What | Where | Values |
|---|---|---|
| Color | `values/colors.xml`, `values-night/colors.xml` | Teal brand, lamp yellow accent, three tool tints, sky sets for night, dawn, day, dusk |
| Type | `Text.*` in `themes.xml` | Poppins for headings and names (covers Hindi), system font for reading |
| Space | `dimens.xml` | 4dp grid, 16dp page side, 12dp gap |
| Corners | `themes.xml` | 32 town, 28 panels and navigation bar, 24 cards, 16 buttons and fields, 14 icon tiles |
| Depth | `Card.List`, navigation bar | 2dp and 8dp shadows, tinted teal |

## Parts

| Part | Use |
|---|---|
| `SkyView` | Home, SOS check, running timer or share, first setup step, welcome, sign-in and sign-up |
| `AuthForm` + `view_auth_header` | Sign-in and sign-up: picture, checked fields, button with progress. A window lights up for each correct field |
| `StrengthView` | Four bars for a new password. Amber, teal, green, never red. The words below the field say the same |
| `IntroActivity` | The introduction video with captions, see [intro video](INTRO_VIDEO.md) |
| `RingView` | Readiness, countdown, time left, how many people were reached |
| `PressDotsView` | The five-press pattern on Home and in setup |
| `LocationView` | Unknown, searching, found, blocked |
| `Rows`, `Sheet` | Every list row, switch, expandable row and bottom sheet |

## Motion

| Moment | Time |
|---|---|
| Press | 70 to 90 ms down, 220 to 320 ms back |
| Tab change | 220 ms |
| Page change | 260 ms |
| Cards entering | 280 ms, 40 ms apart |
| Windows lighting up | 260 ms each, 110 ms apart, never longer than 2.5 s |
| Caption change in the introduction | 220 ms |
| Breathing of the SOS button | 4.4 s loop, only while visible |

"Less motion" in Settings and "Remove animations" on the phone stop the breathing, entrances and other custom effects. The introduction
video then waits until you press play.

## Decided against

- **Dynamic color**: wallpaper colors could make other things red and would break the checked contrast.
- **A built-in map**: needs an API key and internet. The app opens the phone's maps app instead.
- **Loading skeletons on Home**: everything there is read from the phone at once.
- **Blur**: slow on mid-range phones, and Android 11 and lower do not support it.
