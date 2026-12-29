# Telegram Pro

An **unofficial** Telegram client for Android: a fork of [Telegram for Android](https://github.com/DrKLO/Telegram) with a simpler main screen and no ads. It is not made or endorsed by Telegram.

**[Download the latest version](https://github.com/dtomayly/Telegram/releases/latest)** (arm64, Android 6 or newer). It installs next to the official app, as `org.telegram.messenger.dtomayly`.

## What is different

**Main screen.** Four switches in Settings → Chat Settings → Other Settings:

| Switch | On | Off | Default |
|---|---|---|---|
| Bottom Bar | The usual bar with Chats, Contacts, Settings and Profile | No bar: Settings is first in the ⋮ menu, and the account icon is in the header | Off |
| New Message and Story Buttons | Floating buttons over the chat list | No buttons | Off |
| Swipe Between Folders | A swipe over the chat list goes to the next or previous folder | A swipe on a chat does the action chosen in "Chat list swipe gesture" | On |
| Chat Preview on Hold | Holding a chat's picture opens a small preview with a menu | Holding a chat's picture marks all its messages as read | Off |

The account icon appears when more than one account is logged in. Tap it to open your profile, swipe it to switch accounts, hold it to see all of them.

**Chats**
- Voice and round video messages remember where you stopped, in every chat, and count as listened to only when played to the end.
- No sponsored messages and no promoted chats.
- Animated profile pictures are shown for everyone, not only for Premium users.

**Updates.** When opened, the app looks for a newer [release](https://github.com/dtomayly/Telegram/releases) here, at most every 6 hours, and offers it in a notification. A tap on the notification downloads the APK in the browser.

**Bug reports.** Settings → Report a Bug opens a new [issue](https://github.com/dtomayly/Telegram/issues) here in the browser, filled in with the app version, phone model and Android version. After a crash, the next start offers a report with the place in the code where it failed. Nothing is sent by the app itself, and the reports have no chats or account data.

## Building

### On GitHub

[`build-apk.yml`](.github/workflows/build-apk.yml) builds the APK and publishes it as a release when `APP_VERSION_CODE` or `APP_VERSION_NAME` changes in [`gradle.properties`](gradle.properties). It can also be started by hand in the Actions tab. For an update to be offered in the app, `APP_VERSION_CODE` has to grow.

It needs these secrets in Settings → Secrets and variables → Actions:

| Secret | Value |
|---|---|
| `TELEGRAM_API_ID`, `TELEGRAM_API_HASH` | From [my.telegram.org](https://my.telegram.org) |
| `SIGNING_KEYSTORE_BASE64` | An Android debug keystore (`~/.android/debug.keystore`) in Base64 |

Keep a copy of the keystore: Android installs an update only if it is signed with the same key.

### On your computer

You need JDK 17, Android SDK 36, NDK 27.2.12479018 and CMake 3.22.1.

1. Clone the repo with its submodules:
   ```bash
   git clone --recursive --shallow-submodules https://github.com/dtomayly/Telegram.git
   ```
2. Create `local.properties` in its folder (git ignores this file):
   ```properties
   sdk.dir=/path/to/Android/Sdk
   TELEGRAM_API_ID=12345
   TELEGRAM_API_HASH=your_api_hash
   SIGNING_STORE_FILE=/path/to/.android/debug.keystore
   ```
   Without `SIGNING_STORE_FILE` the APK is signed with the sample key of this repo, which is public.
3. Build the arm64 APK:
   ```bash
   ./gradlew -I .github/ci.init.gradle -Pandroid.injected.build.abi=arm64-v8a -Pandroid.injected.testOnly=false :TMessagesProj_App:assembleAfatDebug
   ```
   It is written to `TMessagesProj_App/build/intermediates/apk/afat/debug/app.apk`.

## License

GNU GPL v2, as the original: see [LICENSE](LICENSE).

---

The rest of this file is the guide of the original project.

## Creating your Telegram Application

We welcome all developers to use our API and source code to create applications on our platform.
There are several things we require from **all developers** for the moment.

1. [**Obtain your own api_id**](https://core.telegram.org/api/obtaining_api_id) for your application.
2. Please **do not** use the name Telegram for your app — or make sure your users understand that it is unofficial.
3. Kindly **do not** use our standard logo (white paper plane in a blue circle) as your app's logo.
3. Please study our [**security guidelines**](https://core.telegram.org/mtproto/security_guidelines) and take good care of your users' data and privacy.
4. Please remember to publish **your** code too in order to comply with the licences.

### API, Protocol documentation

Telegram API manuals: https://core.telegram.org/api

MTproto protocol manuals: https://core.telegram.org/mtproto

### Compilation Guide

**Note**: In order to support [reproducible builds](https://core.telegram.org/reproducible-builds), this repo contains dummy release.keystore,  google-services.json and filled variables inside BuildVars.java. Before publishing your own APKs please make sure to replace all these files with your own.

You will require Android Studio 2025.1.4, Android NDK 27.2.12479018 and Android SDK 36.

1. Clone the Telegram source code with its submodules:
   ```bash
   git clone --recursive --shallow-submodules https://github.com/DrKLO/Telegram.git Telegram
   ```
   In case you forgot the `--recursive` flag, change to the `Telegram` directory and run:
   ```bash
   git submodule init && git submodule update --init --recursive --depth=1
   ```
2. Copy your release.keystore into TMessagesProj/config
3. Fill out RELEASE_KEY_PASSWORD, RELEASE_KEY_ALIAS, RELEASE_STORE_PASSWORD in gradle.properties to access your  release.keystore
4.  Go to https://console.firebase.google.com/, create two android apps with application IDs org.telegram.messenger and org.telegram.messenger.beta, turn on firebase messaging and download google-services.json, which should be copied to the same folder as TMessagesProj.
5. Open the project in the Studio (note that it should be opened, NOT imported).
6. Fill out values in TMessagesProj/src/main/java/org/telegram/messenger/BuildVars.java – there’s a link for each of the variables showing where and which data to obtain.
7. You are ready to compile Telegram.

### Localization

We moved all translations to https://translations.telegram.org/en/android/. Please use it.
