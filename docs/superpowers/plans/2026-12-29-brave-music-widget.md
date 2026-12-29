# Brave Music Widget Implementation Plan

**Goal:** a Home screen widget that controls media playing in Brave.
**Tech Stack:** Kotlin, Android framework only; JUnit 4 and Robolectric for tests.
**Spec:** `docs/superpowers/specs/2026-12-29-brave-music-widget-design.md`

## Global Constraints
minSdk 29, targetSdk 35, no INTERNET permission, no runtime dependencies.

## Review Focus
- Session with no metadata yet: show a fallback title, do not crash.
- Several sessions (Spotify app, Brave): only Brave; a playing one wins.
- Site without previous/next: buttons dimmed and disabled.
- Very large artwork: scaled down before it goes to the launcher.
- Access revoked or Brave closed: a clear state, never stale controls.

## Tasks
- [x] 1. `PlayerState` and `BraveMedia.pick`, with tests
- [x] 2. `WidgetRenderer` and the three layouts, with tests
- [x] 3. `MediaListenerService`, `MusicWidgetProvider`, `SetupActivity`, manifest
- [x] 4. GitHub Actions: test, build, upload the APK
- [x] 5. README with install steps
