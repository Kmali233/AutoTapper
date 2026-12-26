<div align="center">

![AutoTapper Banner](docs/assets/banner.svg)

<p>
  <a href="https://github.com/Kmali233/AutoTapper/releases/latest">
    <img src="https://img.shields.io/badge/Download-Latest%20APK%20(v2.9.1)-22c55e?style=for-the-badge&logo=android&logoColor=white" alt="Download Latest APK"/>
  </a>
  <a href="https://github.com/Kmali233/AutoTapper/releases">
    <img src="https://img.shields.io/badge/Releases-v1.0%20~%20v2.9.1-38bdf8?style=for-the-badge&logo=github" alt="All Releases"/>
  </a>
  <img src="https://img.shields.io/badge/Android-11%2B%20(API%2030)-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 11+"/>
  <img src="https://img.shields.io/badge/Root-Not%20Required-f59e0b?style=for-the-badge" alt="No Root"/>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-MIT-a855f7?style=for-the-badge" alt="MIT License"/>
  </a>
</p>

<p>
  <a href="README.md">简体中文</a> | <b>English</b> ·
  <a href="#-download--installation">Download</a> ·
  <a href="#-demo">Demo</a> ·
  <a href="#-one-time-calibration">Calibration</a> ·
  <a href="CHANGELOG.md">Changelog</a>
</p>

</div>

---

**AutoTapper** is a lightweight, pure-Java, zero-dependency, **zero-root Android Accessibility automation app** with two modes:

1. **Clash of Clans Smart Mode**: Powered by Android 11+ `AccessibilityService.takeScreenshot` and a pure-Java template matching + digit OCR engine. Automates the full farming loop: **Loot Filter (skip low loot) → Dual Pinch-Zoom Out → Staggered 3-Finger Troop Deploy + Leftover Sweep → Dedicated Hero Tap-to-Deploy & Ability → Return Home → Dynamic Wall Scroll & Gold-then-Elixir Upgrading** with **triple gem-safety shields**.
2. **Generic Script Mode**: Run custom touch scripts (`tap`, `press`, `drag`, `wait`) with random anti-detection jitter and a one-tap floating coordinate picker.

---

## 📦 Download & Installation

> **👇 Want the ready-to-install APK? Download it directly from the [GitHub Releases](https://github.com/Kmali233/AutoTapper/releases) page!**

| Link | Details |
| --- | --- |
| [**👉 Latest Release (v2.9.1)**](https://github.com/Kmali233/AutoTapper/releases/latest) | Download **`AutoTapper-v2.9.1.apk`** under the **Assets** section |
| [**📚 All Releases (`v1.0` ~ `v2.9.1`)**](https://github.com/Kmali233/AutoTapper/releases) | Full version history ordered newest-first |

### Requirements & Setup
- **Android 11 (API 30)+**, **No Root required**.
- **Android 13+ Restricted Settings**: If Android blocks enabling Accessibility, go to `Settings → Apps → AutoTapper → ⋮ (top-right) → Allow restricted settings`, then enable the service.
- **Keep Alive on Chinese ROMs (MIUI / ColorOS / OriginOS / HarmonyOS)**: Enable Auto-Start, set Battery to Unrestricted, and lock the app in Recents.
- **Backup & Restore**: Use **Export Backup / Import Restore** at the top of the app to save all settings, calibration points, and template PNGs into a portable `AutoTapper-backup.zip`.

---

## 🎬 Demo

<div align="center">
  <img src="docs/assets/workflow.gif" alt="AutoTapper Workflow Demo" width="760"/>
</div>

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/assets/calib-ui.jpg" alt="Floating Bar and Calibration" width="100%"/><br/>
      <b>Compact Horizontal Bar + In-Game Calibration & Live Match Tester</b>
    </td>
    <td align="center" width="50%">
      <img src="docs/assets/loot-filter.jpg" alt="Loot OCR" width="100%"/><br/>
      <b>Zero-Calibration Loot OCR (Default ≥ 1,000,000 Gold or Elixir)</b>
    </td>
  </tr>
</table>

---

## ✨ Key Features

- **Custom Tactical Playbook Board**: Tap **战术 (Tactics)** on the floating bar to freeze the battlefield as a drawing canvas — tap for single clicks (select troops/deploy heroes/trigger abilities), press-and-hold for stream drops, drag for line spreads, insert `+3s Wait`, undo/clear, and replay your exact deployment sequence every battle (with optional leftover troop sweep).
- **Smart Loot OCR Filter**: Auto-anchors onto top-left Gold & Elixir icons and extracts outlined digits via 8-connected components (immune to white snow backgrounds). Attacks only when Gold or Elixir meets your configurable threshold (default `1,000,000`), otherwise taps **Next**.
- **Pinch-Zoom + 3-Finger Deploy + Leftover Sweep**: Zooms out the map twice before deploying, uses staggered 3-finger holds until each troop card desaturates (empty), then runs a second pass to sweep any remaining troops.
- **Dedicated Hero Bar (2 Taps Only)**: Taps once to deploy each hero, waits a configurable delay (default `3s`), checks whether the battle already ended, then taps once to trigger abilities—never stalls past the end screen.
- **Dynamic Wall Finder (Gold → Elixir)**: Smoothly scrolls the build menu to locate your calibrated lowest wall tier icon, upgrades with Gold first, then automatically falls back to Elixir when Gold runs out.
- **Triple Gem-Safety Shield**:
  1. Checks red-text pixel ratio (`>= 0.025`) before tapping upgrade;
  2. Requires **both** the calibrated green Confirm and orange Cancel buttons to match on the confirmation dialog (presses Back immediately on unexpected/gem dialogs);
  3. Verifies actual resource-bar pixel deduction after confirming.
- **One-Click ZIP Backup**: Uses Android SAF (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`) with zero storage permissions.

---

## 🎯 One-Time Calibration

1. Enable Accessibility Service, select **Clash of Clans Auto Mode**, and tap **Save**.
2. Open the game in landscape and tap **Calibrate (校准)** on the top floating bar to sample each UI element once:
   - Lobby: Battle button, Build button
   - Battle panel & Army screen: Search button, Attack! button
   - Scouting screen: Next button, Troop first/last slot (before heroes), Hero first/last slot, Deploy points 1–4
   - End screen: Return Home button
   - Build menu (scrolled to walls): Lowest wall icon template, Gold digits, Menu close `X`
   - Wall selected: Gold Upgrade button (Elixir Upgrade & Elixir digits are optional—auto-offset if omitted)
   - Upgrade confirmation popup: Confirm button, Cancel button (then tap Cancel manually)
3. Tap **Recognition Test (识别测试)** to verify `✓` scores, then hit **▶ Start** in the lobby.

---

## ⚠️ Disclaimer

This project is provided solely for educational purposes and research into Android Accessibility APIs and lightweight on-device computer vision. Automated gameplay violates Supercell's Terms of Service and carries account suspension or ban risks. Use at your own discretion and risk.
