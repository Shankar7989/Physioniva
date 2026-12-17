# PhysioNiva Android app

This Android Studio project wraps the PhysioNiva HTML app in a WebView. The
page is bundled in `app/src/main/assets/index.html`; app records are stored in
that app installation's WebView storage and do not sync to other phones.

Open the `android` folder in Android Studio, let Gradle sync, then run the
`app` configuration on a device or emulator. Camera access is requested only
when a physio starts a movement check. Photo selection is supported by the
profile form. The owner sign-in is initialized on first use and is only a
local convenience; it is not a security boundary.

The app still loads fonts, charts, QR generation, and movement tracking from
external CDNs, so those features need an internet connection. Payments remain
a prototype flow: the page does not verify or transfer real money.
Do not use this standalone prototype to store sensitive patient data.

The local storage implementation is covered by `node --test tests/*.test.mjs`
from this folder. This environment has no Android SDK or Gradle installation,
so an APK build must be completed in Android Studio.
