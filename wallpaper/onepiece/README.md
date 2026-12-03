# One Piece — Gear 5 Interactive Live Wallpaper

An interactive **Monkey D. Luffy → Gear 5 (Sun God Nika)** live desktop wallpaper built for **Windows 10 / 11** (standalone, **no Wallpaper Engine required**), also compatible with **Wallpaper Engine**, **Lively Wallpaper**, and modern browsers.

---

## Features

- **Pixel-Aligned Dual Artwork (`1920x1080`)**: Smoothly morphs Base Luffy into Gear 5 Nika in place while keeping the left side dark and clean for desktop icons.
- **Organic Cloud-Smoke Hover Reveal**: Feathered billowing portal with crackling **Nika white-violet** and **Conqueror's Haki black-crimson** lightning, sparks, and drifting storm mist.
- **Desktop Click & Awakening Interactions**:
  - **Move Cursor**: Carves an undulating Gear 5 energy portal & 3D parallax camera motion (works behind desktop icons).
  - **Single-Click Desktop**: Fires a multi-band Conqueror's Haki / Nika plasma shockwave with branching lightning.
  - **Double-Click Desktop** *(or left-click tray icon)*: Triggers a full-screen **Gear 5 Awakening Wave** with rotating Nika moonlight god-rays and **Drums of Liberation** pulse.
- **Drums of Liberation Quotes**: After the transformation title (`GEAR FIVE` / `MONKEY D. LUFFY`), iconic One Piece quotes appear in classic black calligraphy typography and cycle automatically.
- **Corner Telemetry HUD**: Frosted-glass bottom-right live clock, date, and reactive Drums of Liberation waveform bars.
- **Smart Auto-Pause**: Automatically pauses rendering whenever a fullscreen app or game is active.

---

## Quick Start (Windows 10 / 11 — No External Apps Needed)

1. Download or clone this `wallpaper/onepiece` folder.
2. Double-click **`Start-Wallpaper.bat`** to launch it directly onto your desktop.
3. *(Optional)* Double-click **`Create-Desktop-Shortcut.bat`** to place a silent **One Piece Gear 5 Wallpaper** shortcut with custom icon on your Desktop.

> **Requirements**: Windows 10 or Windows 11 (x64) with Microsoft Edge WebView2 Runtime (pre-installed on Windows 11 and most Windows 10 systems).

---

## System Tray Controls

- **Left-click tray icon**: Trigger / toggle **Gear 5 Awakening Wave**.
- **Right-click tray icon**:
  - **Wallpaper Mode**: `Hover Rift (Base -> Gear 5)` / `Full Gear 5 Awakened` / `Drums of Liberation (Auto Pulse)`
  - **HUD Overlay Style**: `Desktop Clean (Corner Clock + Bars)` / `Compact Status Pill Only` / `Pure Art (No Overlay)`
  - **Show Quotes After Transformation** / **Next Random Quote**
  - **Ultra VFX** toggle
  - **Pause on Fullscreen Apps** toggle
  - **Start with Windows** toggle
  - **Re-attach Desktop Layer** / **Exit Wallpaper**

---

## Alternative Usage

- **Wallpaper Engine**: Open Wallpaper Engine → **Open Wallpaper** → select `project.json` (or `wallpaper.html`).
- **Browser / Lively Wallpaper**: Open `wallpaper.html` directly (supports `?mode=rift|awakened|pulse`, `?hud=clean|emblem|none`, `?quotes=0|1`, `?vfx=balanced`).

---

## Credits

- Original canvas hover-reveal concept inspired by [SinghalAyushh/One-Piece](https://github.com/SinghalAyushh/One-Piece) (`one-piece-gear5-reveal.html` included for reference).
- Packaged and enhanced for **Zenkai** (`Nyyrox/Zenkai`).
