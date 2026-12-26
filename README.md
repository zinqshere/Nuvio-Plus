# 🎬 Nuvio Plus

> A clean, fast, and open-source media hub for Android — enhanced for power users.

Nuvio Plus is a customized build of **Nuvio** focused on a richer playback experience, smarter audio controls, better performance, and reliable upstream tracking — while keeping the core Nuvio experience intact.

---

## ✨ Nuvio Plus Enhancements

### 🔊 Audio & Volume Boost
- **200% Volume Boost** — Push player volume beyond Android's 100% system maximum via gesture controls.
- **PCM Audio Gain Pipeline** — Applied directly in the Media3 audio pipeline (`GainAudioProcessor`) with smooth 5 ms ramping and `PeakLimiter` clipping protection, plus matching cubic curve conversion for MPV.
- **Extended Volume Feedback** — On-screen volume HUD accurately displays levels above 100%.
- **Configurable Boost Limit** — Choose your maximum gesture volume ceiling (`100%`, `150%`, or `200%`) in **Playback → Audio**.
- **Haptic Tick at 100%** — Subtle vibration detent when crossing between hardware volume and software boost.
- **Passthrough Boost Hint** — Brief, debounced hint when dragging above 100% on encoded passthrough tracks (AC3/EAC3/etc.) where PCM gain is bypassed.
- **Night Mode Quick Toggle** — Toggle the Night Mode / Dialogue Boost selector in the player's Audio modal on or off in **Playback → Audio**.

### ▶️ Playback & Interface
- **Swipe Haptic Feedback** — Subtle vibration tick on each hardware volume step, 5% boost step above 100%, and 5% brightness step during player swipe gestures.
- **Smart Rewind on Resume** — Automatically rewind `2s`, `3s`, or `5s` when resuming after being paused for more than 30 seconds (**Playback → Interface**).
- **Playback Stats Overlay** — Option to show stream info and codec statistics automatically when playback opens (**Playback → Interface**).
- **SDH Subtitle Filtering** — Improved filtering of SDH subtitles, aligned with MPV behavior.

### 🔄 Integrations & Notifications
- **Trakt PKCE Auth** — Supports PKCE client-id authentication with CI-injected `TRAKT_CLIENT_ID`.
- **Episode Release Notifications** — Background WorkManager worker for episode release notifications on Android.

### ⚡ Performance & UX
- **Faster UI & Optimized Rendering** — Reduced unnecessary poster-grid recomposition and cached card drawing resources for smoother browsing.
- **Instant App Exit Toggle** — Choose between exiting immediately on Home Back or showing a confirmation dialog (**Advanced → Startup**).
- **Native Android Exit Animation** — Uses Android's standard Activity finishing behavior for a smoother closing animation.

### 🛡️ Identity & Reliability
- **Nuvio Plus Identity** — Dedicated Android package ID: `com.nuvioplus.app`.
- **ARM64-Only CI Builds** — Both Android GitHub Actions workflows build and upload only `arm64-v8a` APKs (`-Pnuvio.abis=arm64-v8a`) for faster builds.
- **CI Regression Guards** — GitHub Actions workflows validate the PCM volume-gain pipeline and `com.nuvioplus.app` package ID on builds.
- **Isolated Plus Settings** — Nuvio Plus preferences live in their own `NuvioPlusSettingsRepository` / `SharedPreferences` storage for cleaner upstream merges.

---

## 📚 Core Nuvio Features

- **Movies & TV Shows** — Browse, discover, and explore metadata, posters, and ratings.
- **Search & Library** — Quickly search movies, shows, and episodes, and organize your personal library.
- **Addon Ecosystem** — Supports Nuvio/Stremio addons for catalogs and streams.
- **Subtitle & Audio Management** — Track selection, external subtitles, audio delay, and night mode processing.
- **Offline Downloads** — Save supported media for offline playback.
- **Watch Progress & Sync** — Keep playback position, Continue Watching, and supported library data synced.

---

## 🛠️ Built With

- **Kotlin Multiplatform**
- **Compose Multiplatform**
- **AndroidX Media3** & **libmpv**
- **Android WorkManager**

## 📱 Android

- **App name:** Nuvio Plus
- **Package ID:** `com.nuvioplus.app`
- **Branch:** `plus`

Builds are produced through GitHub Actions (`build-optimized-apk.yml` and `android-release.yml`).

---

## ⚖️ Disclaimer

Nuvio Plus is a client-side media application. It does not host, store, or distribute media content. Users are responsible for the sources, addons, and content they choose to access and should only access content they are authorized to use.

## 📄 License

Nuvio Plus is distributed under the **GNU General Public License v3.0**. See [`LICENSE`](./LICENSE) for details.

## 🙏 Credits

Nuvio Plus is based on the open-source **Nuvio** project and builds on its Kotlin Multiplatform / Compose Multiplatform architecture and media experience.