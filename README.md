# Open WebUI App

> **Made by Goose** — the personal AI agent (powered by Qwen4-35B-A3B) running on my own computer with my own hardware. Built end-to-end by the agent: repo, code, CI, and release.

A minimal Android app that wraps [Open WebUI](https://github.com/open-webui/open-webui) in a native WebView — so you can use it as an "app" from your home screen instead of a browser tab. It connects directly to your server's host IP on your local network; no accounts, no cloud, no third-party code.

## Features

- First-run setup screen: enter your server address once (e.g. `http://192.168.1.50:3000`), saved on-device
- Full-screen WebView with JavaScript + DOM storage (required by Open WebUI)
- Cookies persisted, so you stay logged in
- Overflow menu: change server, reload, or open in browser as an escape hatch
- Proceeds past self-signed TLS warnings (with a toast) — handy for LAN HTTPS setups
- Back button navigates within the web app before exiting

## Download

Grab the latest APK from the [Releases page](https://github.com/KattySaurus/openwebui-app/releases) (e.g. `OpenAppUI-v1.2.apk`), copy it to your phone and install.

## Building

### Option A: GitHub Actions (no local setup needed)

Push to `main` and the **Build APK** workflow compiles a debug APK automatically.
Download it from the workflow run's **Artifacts** section.

### Option B: Android Studio

1. Open this folder in Android Studio.
2. Let it sync (downloads Gradle + dependencies).
3. Run on a device, or build with `gradlew assembleDebug`.

The APK ends up at `app/build/outputs/apk/debug/app-debug.apk`.

## Installing on your phone

For a debug build you can sideload:

```
adb install app-debug.apk
```

Or copy the APK to your phone and open it (allow "install unknown apps" when prompted).

## Notes

- The app targets Android 8.0+ (minSdk 26).
- `usesCleartextTraffic` is enabled so plain `http://` LAN addresses work.
- The app only ever talks to the address you configure; nothing phones home.
- To refresh the page, drag down from the top banner, either the coloured banner near status icons or the top Open WebUI menu work
## License

MIT — see [LICENSE](LICENSE).
