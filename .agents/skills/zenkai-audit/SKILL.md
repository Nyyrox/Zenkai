---
name: zenkai-audit
description: Audit the whole Zenkai Android app as a product designer and performance engineer, then plan how to simplify it, fix spacing, bugs and resource waste. Use when asked to reduce complexity, declutter, check what is wrong, check performance, or review the app as a whole. Produces a report and plan first, no code changes.
---

# Zenkai audit

Act as a senior mobile product designer and Android performance engineer. The app feels like several apps packed into one. Find out why, with evidence, and plan the fix.

**Phase 1 and 2 change no code.** Never delete or hide a feature without the user's explicit "yes" for that feature.

## Rules for findings

- Every finding cites file and line, or a measurement. No generic advice.
- Label each one **verified** (read in code or measured) or **suspected** (needs a device).
- Read the code before judging it. Do not guess from file names.

## Phase 1: audit

### A. Product and complexity
- Map every screen, how to reach it, and taps needed. Draw it as a tree.
- Find: features reachable from several places, rows repeating on one screen, screens with overlapping purpose, settings nobody needs to choose, promos inside content feeds.
- Count shelves on Home per tab. Flag anything past 6 before "see more".
- Rate each feature: core / secondary / rarely used. Say what the rating is based on.

### B. Design
- Spacing off the 4/8/12/16/18/32dp scale, different margins between screens.
- Different components doing the same job (cards, headers, chips, buttons, dialogs).
- Targets under 44dp, low contrast, text clipping at large font size, content under status bar or dock.
- Missing loading, empty, error and offline states.

### C. Bugs
- Lists or order that change on their own (`shuffled()` or `Random` inside `remember` keyed on loading data).
- `remember` keys that never change, so results go stale.
- Lazy lists without stable keys, or with keys that can repeat.
- Effects that restart too often or never stop, state lost on rotation or tab switch.
- Swallowed exceptions, network calls with no timeout or retry, main thread I/O.

### D. Resources
- Blur: count the blur layers live at once per screen (Haze, `Modifier.blur`, `RenderEffect`, Prismal).
- Endless animation: snowfall, Ken Burns zoom, shimmer, auto carousels. Do they stop off screen and in power saving?
- Images: decode size against display size, the same image loaded twice.
- Network: duplicate requests, everything loaded at startup, hidden tabs still loading.
- Video: players and trailers released when not visible.
- APK: unused dependencies, assets and dead code.

Measure where a device is connected:

```
adb shell dumpsys gfxinfo <package> reset
# scroll the screen for 20 seconds
adb shell dumpsys gfxinfo <package>
adb shell dumpsys meminfo <package>
```

Measure a release build; debug builds make Compose look much slower. Without a device, say so and mark resource findings suspected.

## Phase 2: report, then stop

1. **Top 5 problems**, one line each.
2. **Table:** issue, evidence, impact (high/medium/low), effort, fix.
3. **Simpler app map:** before and after. For each feature: keep, merge, move or remove, with the reason. Aim for at most 4 bottom destinations and one home for each feature.
4. **Order of work:** crashes and data loss, then resource waste, then structure, then visual polish.

Ask which items to do. Wait.

## Phase 3: fix

- One item per commit, compile after each.
- Screen redesigns follow the `zenkai-redesign` skill.
- After a resource fix, measure again and show before and after numbers.
