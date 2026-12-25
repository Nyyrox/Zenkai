---
name: zenkai-redesign
description: Full layout redesign (not a recolour) of a Zenkai Android (Jetpack Compose) screen or section in the monochrome, Mochy-inspired Material 3 style with progressive blur, spring motion and haptics. Use when asked to redesign, restyle, polish or "make like home" any Zenkai UI such as Profile, Public Profile, Customize, Wrapped, Zenka AI settings, Manga, Novel, Shorts or Live TV.
---

# Zenkai redesign

Redesign one section at a time to a premium standard matching Home. **Rebuild the layout and spacing; keep the behaviour.** A diff that only changes colours, corner radii or font sizes is a failed task.

**Do not write code until the user approves the plan.**

## Scope rules

- Touch only the section the user named. If a shared component must change, say which other screens use it first.
- Keep every feature, callback, ViewModel call, navigation route, dialog and offline/loading/error/empty state.
- No new dependencies. Haze, Coil 3 and Material icons are already in the project.
- Inside the named section, rewrite layout code freely: reorder, regroup, replace containers. Outside it, change nothing.
- Keep each file's existing line endings (many are CRLF).
- Mochy-Music (github.com/realidkroo/Mochy-Music) is a visual reference only. It is GPL-3: never copy or translate its code.

## Phase 1: audit (no code)

Read the whole screen and every composable it calls. Then write:

1. **Inventory:** every element, action and state (loading, empty, error, offline, signed out). Nothing here may disappear.
2. **Current layout:** an ASCII wireframe, top to bottom, with the real dp values from the code.
3. **Problems:** at least 8, each tied to a line. Look for: equal weight everywhere, no primary action, uneven gaps, off-grid values, nested boxes, borders on everything, cramped rows, targets under 44dp, content under the status bar or dock.

## Phase 2: plan, then stop

1. **New wireframe** with every gap, padding and height labelled.
2. **Hierarchy:** the one thing seen first, second and third.
3. **What moved:** old position to new position for each inventory item.
4. At least **3 structural changes** (regrouping, new header, list to tiles, merged cards, hero added or removed).

Show this and wait for "ok". If the user asks for changes, redraw it.

## Phase 3: build

Build exactly the approved wireframe, section by section. Compile with `./gradlew :app:compileDebugKotlin` (check the module name in settings.gradle) and fix all errors.

## Phase 4: verify

1. If a device is connected: `./gradlew installDebug`, open the screen, `adb exec-out screencap -p > screen.png`, look at it and compare with the wireframe. Fix and repeat. With no device, say it was not checked visually.
2. Run `grep -nE '[0-9]+\.dp' <files>` and justify or fix every value off the scale.
3. Tick off the inventory.

## Reuse these

| Helper | Where | Use |
|---|---|---|
| `rememberHomePalette()` | `ui/screens/HomeScreen.kt` | All colours |
| `SectionTitle(title, p, subtitle, onSeeAll, trailingContent)` | same | Section headers |
| `Modifier.pressable(onClick)` / `Modifier.tap(onClick)` | same | Card press / small targets |
| `Modifier.shimmer(p)` | same | Image placeholders |
| `HomeEdgeBlur(haze, atTop, tint, modifier)` | same | Top and bottom blur |
| `rememberLightweightBlurSupported()` | `ui/components/OTTComponents.kt` | Gate for every blur |
| `Modifier.zenkaiFocus(shape)` | `ui/adaptive` | TV and keyboard focus |
| `LocalZenkaiDeviceProfile.current` | `ui/adaptive` | Phone / rail / TV padding |

`HomePalette`, `SectionTitle` and the modifiers are `internal`. If `ui/components/ZenkaiUi.kt` exists, read it and reuse its cards, rows and switches too.

## Visual system

- Two colours: `p.bg` and `p.text`, with `p.textSub` / `p.textMuted` for hierarchy. Selected or primary = `p.accentA` fill with `p.onAccent` content.
- No red, gradients of hue or coloured icons in app chrome. Artwork supplies the colour. Destructive actions are confirmed by dialog.
- Text on artwork is always white over a dark fade, in light and dark themes.
- Corners: 22dp cards, 14dp elements nested inside a card, `CircleShape` for pills and icon buttons.
- Type: 21sp Bold section title, 15sp Bold card title, 12-13sp supporting text. One line with ellipsis for titles.
- Touch targets at least 44dp, even when the visible circle is 28dp.
- Borders: 1dp `p.glassBorder`, on the outer container only. No drop shadows.

## Spacing scale

Use only these. Define them once as named values in the screen's file.

| Token | Value | Use |
|---|---|---|
| `xs` | 4dp | title to subtitle |
| `s` | 8dp | icon to label, items in a group |
| `m` | 12dp | rows inside a card |
| `l` | 16dp | card padding, between cards |
| `edge` | 18dp | screen left and right (match Home) |
| `xl` | 32dp | between sections |

- Space between sections is at least twice the space inside them.
- One left alignment line per screen: headings, cards and text start on it.
- Rows are at least 56dp tall.

## Premium checks

Reject the result if any is true:

- Every block looks equally important.
- A card sits inside a card, or every element has its own border.
- More than one filled white button is visible at once.
- A screen is a plain stack of identical rows with no grouping.
- Loading shows only a centred spinner where a skeleton of the layout would fit.
- Empty or error states are a bare line of text with no icon or action.

## Screen blueprints

Starting points; adapt to the real inventory.

- **Profile:** banner under status bar, avatar overlapping it, name and handle, stats in one strip, one primary action, sliding tabs, content.
- **Settings pages:** large collapsing title, grouped containers with section labels, one-line summaries.
- **Customize:** live preview pinned on top, category switcher, option grid below, selection applies to the preview at once.
- **Wrapped:** one idea per full screen, huge number, short caption, progress segments on top.
- **Feeds (Manga, Novel, Shorts, Live TV):** hero, continue row, then shelves with `SectionTitle`.

## Layout patterns

- **Grouped settings:** section label, then one 22dp container holding rows (icon, title, one-line summary, trailing control).
- **Destinations:** two-column tiles for the 2-4 most used, grouped rows for the rest.
- **Media:** horizontal `LazyRow` with stable keys, `contentPadding` 18dp, 14dp spacing.
- **Hero:** full bleed under the header, 68% of screen height clamped to 440-600dp, details bottom-aligned.
- **Filters and tabs:** one frosted capsule with a sliding thumb (see `CategorySwitcher` in `UnifiedHomeScreen.kt`; it is `private` and typed to `HomeCategory`, so generalise it only if a second screen needs it).

## Header and blur

```kotlin
val blurOk = rememberLightweightBlurSupported()
val haze = remember(blurOk) { if (blurOk) HazeState() else null }
var headerHeight by remember { mutableStateOf(0.dp) }
val density = LocalDensity.current

Box(Modifier.fillMaxSize()) {
    Box(
        Modifier.fillMaxSize()
            .then(if (haze != null) Modifier.hazeSource(haze) else Modifier)
            .background(p.bg)
    ) { /* list; top contentPadding = headerHeight */ }

    HomeEdgeBlur(
        haze, atTop = true, tint = p.bg,
        modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().height(headerHeight + 28.dp)
    )
    Box(Modifier.onSizeChanged { headerHeight = with(density) { it.height.toDp() } }) {
        /* header, including status bar inset */
    }
}
```

- The blur and header are siblings of the `hazeSource`, never children of it.
- Bottom blur: 120dp at `Alignment.BottomCenter`, only where the bottom dock is visible.
- Lists need about 110dp bottom padding to clear the dock.

## Motion

| Moment | Spec |
|---|---|
| Sliding selection | `spring(dampingRatio = 0.75f, stiffness = 400f)` |
| Press zoom on artwork | 1.06x, `spring(0.6f, 260f)` |
| Carousel advance | every 5.5s, `tween(1100, easing = CubicBezierEasing(0.32f, 0f, 0.15f, 1f))` |
| Header collapse | `tween(260, easing = FastOutSlowInEasing)` |

- Animate in `graphicsLayer` and read scroll or pager state inside it, so frames do not recompose.
- Looping carousel: `pageCount = Int.MAX_VALUE`, start near the middle, index with `page.mod(count)`; one page when `count == 1`.
- Auto motion pauses while touched or while the list scrolls.
- Observe touches on `PointerEventPass.Initial` without consuming them, so swipes still work.

## Haptics

`LocalHapticFeedback.current.performHapticFeedback(HapticFeedbackType.TextHandleMove)`

- Yes: selection changes, toggles, a swipe landing on a new page.
- No: auto advance, plain scrolling, reselecting the current item.

## Performance and fallbacks

- Every blur sits behind `rememberLightweightBlurSupported()` (off below Android 12, in power saving and on low-RAM devices). The fallback dark fade must still be readable.
- At most one blurred copy per visible page. Never blur inside every row of a list.
- Lazy lists with stable keys. `remember` anything filtered or sorted.

## Done when

- [ ] Matches the approved wireframe
- [ ] Layout and spacing changed, not just styling
- [ ] Compiles with no new errors
- [ ] All earlier features and states still work
- [ ] Dark and light themes readable
- [ ] Blur off (power saving) still looks right
- [ ] Nothing hidden under status bar, header or dock
- [ ] TV/rail focus still reachable
- [ ] Line endings unchanged in the diff
