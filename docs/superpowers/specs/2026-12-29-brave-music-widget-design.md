# Brave Music Widget: design

**Why:** control music already playing in Brave on Android (mainly the Spotify and
YouTube Music mobile sites) from the Home screen, without opening the browser.

**Goals**
- Show artwork, title and artist; play/pause, previous, next.
- Dim previous/next when the site does not offer them.
- Only Brave (stable, beta, nightly). Other players are ignored.
- Tapping artwork or text opens Brave. Idle state offers "Open Brave".
- Resizable, light and dark. 4x2: square artwork top left with the text beside it, buttons
  across the full bottom half. 4x1: artwork fills the left side, text above buttons.
  2x2: artwork across the top 38%, text and full-width buttons below.
  Other tall shapes: artwork on top. Very low: a single row.
  Artwork is cropped to fill its area.

**Non-goals:** playing audio itself, playlists, search, seeking, other browsers.

**Constraints:** no INTERNET permission, no analytics, no runtime dependencies in the widget.
Notification access is required by Android to read media sessions; the listener
opts out of conversations and alerting notifications. Silent and ongoing ones must
get through: Android 17 freezes listeners, and only a notification wakes them. The
listener checks the sending app and nothing else. Android 10 (API 29) or later.

**Approaches**
1. *Native app widget + MediaSession* (chosen): the only way to control Brave.
2. Brave extension: mobile Brave does not support these.
3. Claude-hosted widget: cannot control another app.

**Several tabs:** Chromium gives each tab its own media session, and a tab the user
has left can still claim to be playing. `SessionPicker` shows the playing tab whose
track is newest. After a pause from the widget it stays on that tab.

**Design:** `BraveListenerService` watches sessions and triggers redraws.
`BraveMedia` finds Brave's session. `PlayerState` is the display model.
`WidgetRenderer` turns it into RemoteViews. `MusicWidgetProvider` handles taps and
looks the session up again on each tap, so a tap never depends on cached state.

**Android Auto (prototype):** `CarMediaService` is a media browser service that owns
a session of its own and copies Brave's metadata and playback state into it. Commands
go back to Brave. It uses `androidx.media`, the one runtime dependency, because that
is the setup Android Auto documents. It exists only while a client is connected, and
accepts only preinstalled Google car and assistant apps. Whether Android Auto accepts
an app that relays another app's audio is unproven until tried in a car.
