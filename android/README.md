# Physioniva Android app

This Android Studio project wraps the PhysioNiva HTML app in a WebView. The
page is bundled in `app/src/main/assets/index.html`; app records are stored in
that app installation's WebView storage and do not sync to other phones.
Physio sign-in uses Firebase Phone Authentication. After sign-in, the account
shows the registered contact details and paid bookings; physios can mark
sessions complete to update their completed-session count. The uploaded
`app/google-services.json` configures the Android app for the `physioniva`
Firebase project.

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
from this folder.

## Build a signed app bundle on GitHub

The `.github/workflows/android-release.yml` workflow builds the signed Android
App Bundle on GitHub, so Android Studio is not needed on a phone. In the
repository, open **Settings → Secrets and variables → Actions** and create
these repository secrets: `UPLOAD_KEYSTORE_BASE64` (the base64-encoded upload
keystore), `KEYSTORE_STORE_PASSWORD`, `KEYSTORE_KEY_ALIAS`, and
`KEYSTORE_KEY_PASSWORD`. Keep the keystore and passwords private; do not put
them in the repository. Then open **Actions**, choose **Build Android App
Bundle**, select **Run workflow**, and wait for the run to finish. Download
the `physioniva-release-aab` artifact from that run. It contains
`app-release.aab`.

## Google Play release preparation

This project is not ready to publish as a production healthcare app. Before
uploading it to Google Play:

- Confirm the permanent package ID, `com.shankar7989.physioniva`, and verify
  that it is the one you want to publish under.
- Register the upload and Play App Signing SHA-1/SHA-256 certificates in
  Firebase Project settings → Your apps → Android app. Phone Authentication
  will not work reliably in production until Firebase and Play integrity can
  verify the signed app.
- Enable the Phone sign-in provider in Firebase Authentication and configure
  Firebase/Google Cloud billing only if your SMS usage exceeds the provider's
  free testing allocation.
- Check the current Play target API requirement. The project currently targets
  API 35.
- Review the branded draft launcher/store icon in
  `store-assets/physioniva-icon-512.png`.
  Draft listing copy and phone-sized preview screenshots are in
  `store-assets/`; capture final screenshots from the tested Android build
  before uploading.
- Add the support contact and a public privacy-policy URL to the Play listing.
- Review the Health apps declaration and complete the Data safety form based
  on the app's actual behavior. The app stores patient records locally,
  requests camera access for movement checks, and loads some features from
  external CDNs.
- Configure a release signing key in Android Studio and keep the key and its
  passwords private. Do not commit them to this repository.
- A private upload keystore named `android/physioniva-upload.jks` has been
  generated locally. Its passwords are stored in the ignored
  `android/local.properties` file. Back up the keystore and passwords outside
  the repository, because losing them may block future Play Store updates.
- Create and test a signed Android App Bundle (`.aab`) in Play Console's
  internal testing track before requesting production access.

The current app is a local-storage prototype: records do not sync between
devices, payment is simulated, and it must not be used for real patient data.
It does not provide production authentication or the cloud backend needed for
large-scale concurrent usage.
