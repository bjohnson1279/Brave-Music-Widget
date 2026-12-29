# Brave Music Widget

An Android Home screen widget that controls music already playing in the Brave
browser, such as the Spotify and YouTube Music sites.

- Artwork, title and artist, with previous, play/pause and next
- Previous and next are dimmed when the site does not offer them
- Tap the artwork or text to open Brave
- Resizable: artwork on the left at 4x2 and 4x1, on top at 2x2, with light and dark looks

Needs Android 10 or later.

## Install

1. Get the APK: open the latest **Build** run under Actions while signed in to
   GitHub, download `brave-music-widget`, and unzip it.
2. Open `app-debug.apk` on the phone and allow the install.
3. Open **Brave Music Widget** and tap **Open notification access**, then turn it on.
   If Android says "Restricted setting", use **Open App info**, the three dots,
   **Allow restricted settings**, and try again.
4. Tap **Add to Home screen**.

### Updating

Each GitHub build is signed with a temporary key, so uninstall the old version
first. To install over it instead, save a debug keystore (Base64) as the
repository secret `DEBUG_KEYSTORE_BASE64`. Never commit the keystore.

## Android Auto (prototype)

The app can show what Brave is playing on the car screen, with play, pause, next
and previous. The sound still comes from Brave. It cannot browse, search or start
music when no Brave tab has a player loaded.

Android Auto hides apps that did not come from Google Play. To show this one:

1. In Android Auto's settings on the phone, tap **Version** until it offers
   developer settings, and accept.
2. Open the three-dot menu, then **Developer settings**, and turn on **Unknown sources**.
3. Reconnect the phone to the car and open **Brave Music** from the car's app list.

Android Auto may also show a small player of its own for Brave, with Brave's lion
logo and 10-second skip buttons. Tapping that one only opens Brave on the phone.
It is not part of this app.

## Privacy

Only Android Auto and Google's assistants may connect to the car service. Every
other app is refused.


Android only shows media sessions to apps with notification access. Android 17
also freezes such an app until a notification arrives, so the app lets silent and
ongoing notifications (the kind media players use) wake it. It checks only which
app sent one, ignores all but Brave's, never reads or stores the content, and has
no internet permission. On Android 12 and later, conversations and alerting
notifications are not delivered to it at all.

## Troubleshooting

If the widget shows the wrong thing, open the app right away and tap **Copy report**.
It lists what Android told the widget, including recent Brave track titles. The
report stays on the phone until you paste it somewhere.

## Develop

`./gradlew testDebugUnitTest lintDebug assembleDebug` (JDK 21 and the Android SDK).
The tests write pictures of the widget to `app/build/widget-previews`.
