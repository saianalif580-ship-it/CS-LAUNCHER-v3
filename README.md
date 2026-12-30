# CS Launcher V3

**CS Launcher V3** is a powerful, next-generation Minecraft: Java Edition launcher for Android devices. Designed from the ground up for smooth mobile gameplay, V3 introduces a sleek landscape-first interface, customizable controls, and seamless modding support.

---

## What's New in V3

### 🎮 Custom Command Buttons (Control Customization)
Take full control of your in-game controls! In the **Control Customization** editor, you can now bind **any custom Minecraft command or chat macro** directly to any on-screen button. Whether you want a one-tap button to switch gamemodes, teleport, or execute server commands, V3 makes it effortless.

### ⚡ 1-Tap Profile Shortcuts
Why navigate through menus every time you want to play? With V3, you can create a **direct home screen shortcut** for any Minecraft version or modded profile. Launch straight into your favorite modpack or server setup with a single tap from your Android home screen!

### 🌙 Pure Dark Graphite UI
Experience a completely redesigned, horizontal-first landscape interface built with a professional **True Neutral Dark Grey & Graphite** theme. No visual clutter—just clean, responsive design optimized for mobile gamers.

### 🧩 Full ModLoader & Resource Support
- **All Minecraft Versions**: Play any version from classic releases up to **1.21+**.
- **Forge, Fabric & Quilt**: Effortlessly install and manage modded profiles.
- **In-App Resource Hub**: Search, browse, and download **Shaders**, **Resource Packs**, and **Mods** directly inside the launcher.
- **Performance Presets**: 1-Click optimization presets for Low-End, Medium, and High-End mobile devices.

### 🔐 Smart Multi-Account Support
- **Microsoft / Mojang Accounts**: Official OAuth authentication for premium servers.
- **Ely.by Accounts**: Seamless authentication with automatic multiplayer skin rendering.
- **Offline Profiles**: Jump straight into singleplayer or offline worlds.

### 🚀 Over-the-Air Updates
Stay up to date automatically! CS Launcher V3 features an **in-launcher update system** that notifies you when a new release is available and downloads updates directly inside the app.

### 🎥 Gameplay Recording
Open the in-game drawer and choose **Start / stop screen recording**. After Android's screen-capture and microphone permission prompts, the launcher records gameplay video and voice audio while hiding its touch controls and launcher HUD overlays. On Android 10 and newer, recordings are saved to **Movies/CS Launcher**; older Android versions use the app's Movies folder. Stop recording from the in-game menu or the persistent recording notification.

---

## Quick Start

1. **Download & Install**: Grab the latest release APK and install it on your Android device (Android 8.0+ supported).
2. **Add Your Account**: Log in with your official Microsoft account, Ely.by account, or create an offline profile.
3. **Customize & Play**: Select your Minecraft version, customize your on-screen control buttons, and hit **Play**!

## Building APKs

Use JDK 17 with the Android SDK, NDK `27.3.13750724`, and CMake `3.22.1`, then run:

```sh
./gradlew :app_pojavlauncher:assembleDebug :app_pojavlauncher:assembleRelease
```

GitHub Actions provisions these tools and publishes both APKs as workflow artifacts. Firebase configuration is optional; provide `GOOGLE_SERVICES_JSON_BASE64` as a repository Actions secret to include it in CI builds.

---

## Community & Support

Join our community to report issues, request features, and share your custom control setups and modpacks!

- **License**: GNU General Public License v3.0 (GPL-3.0)
