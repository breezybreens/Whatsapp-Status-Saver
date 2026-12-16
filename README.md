<div align="center">

<img src="app/src/main/ic_whatsapp_status_saver_launcher-playstore.png" width="112" alt="Statuses Saver icon"/>

# Statuses Saver

**Keep the statuses you love.** View a status in WhatsApp, then save or share the photo or video in one tap. Everything stays on your phone.

[![Kotlin](https://img.shields.io/badge/Kotlin-2.3-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Min SDK](https://img.shields.io/badge/minSdk-24-0B7A5C)](https://developer.android.com/about/versions/nougat)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue)](#license)

<a href="https://play.google.com/store/apps/details?id=com.breens.whatsappstatussaver"><img alt="Get it on Google Play" src="https://play.google.com/intl/en_us/badges/images/generic/en_badge_web_generic.png" height="80"/></a>

**[Website](https://breezybreens.github.io/statuses-saver/)** · [Privacy policy](https://breezybreens.github.io/statuses-saver-privacy/) · [Terms of use](https://breezybreens.github.io/statuses-saver-privacy/terms)

</div>

> [!NOTE]
> `master` holds **Statuses Saver 2.0**, which isn't on Google Play yet. The Play Store has 1.x until the 2.0 rollout.

## Screenshots

<p align="center">
  <img src="screenshots/onboarding.png" width="240" alt="Onboarding: Keep the statuses you love"/>
  <img src="screenshots/settings.png" width="240" alt="Settings: theme, new-status notifications, battery, language and storage"/>
  <img src="screenshots/battery-help.png" width="240" alt="Battery help sheet with steps for Samsung phones"/>
</p>

## Features

- **Photos and videos in one place.** Statuses you've viewed show in grids grouped by day, with a **NEW** badge on the ones you haven't opened here yet.
- **A full-screen viewer.** Swipe between statuses, play videos, then save or share from the viewer.
- **Multi-select.** Long-press to pick several statuses and save or share them all at once.
- **Saved tab.** Everything you've saved, in `Pictures/Statuses Saver` and `Movies/Statuses Saver`.
- **New-status notifications** *(experimental)*. View a status in WhatsApp and get a notification with **Save**, **Share** and **Open** buttons, with no need to open the app. Undo is one tap away.
- **WhatsApp and WhatsApp Business.** Choose which apps to read statuses from.
- **Light and dark themes**, and **5 languages**: English, Spanish, Brazilian Portuguese, Hindi and Swahili, switchable per app.
- **Accessible.** Content descriptions, 48 dp touch targets and TalkBack actions in the viewer.

## What's new in 2.0

| Milestone | What changed |
|---|---|
| M0: Spike | AGP 9 with built-in Kotlin, Gradle 9.9, version catalog, KSP, Coil 3, and the [Jenga](https://github.com/joelkanyi/jenga) design system |
| M1: Foundation | Status access through the Storage Access Framework on Android 10+ (storage permission on 7–9), fixes for saving and sharing, and an analytics layer |
| M2: UI | A full redesign with Jenga: new screens, the viewer, themes, per-app language and an accessibility pass |
| M3: Watcher | Live new-status notifications with a Save button, permission requests at the moment you turn them on, and battery help for each phone brand |
| Brand | A new icon (a dashed status ring around a download arrow) and an animated splash screen |

## Tech stack

| | |
|---|---|
| **Language** | [Kotlin](https://kotlinlang.org) 2.3, Coroutines and Flow |
| **UI** | [Jetpack Compose](https://developer.android.com/jetpack/compose), Material 3, [Jenga](https://github.com/joelkanyi/jenga) design system |
| **Architecture** | MVVM with unidirectional data flow, organised into feature packages |
| **DI** | [Hilt](https://dagger.dev/hilt/) |
| **Navigation** | [Navigation Compose](https://developer.android.com/jetpack/compose/navigation) with type-safe routes |
| **Storage** | [DataStore](https://developer.android.com/topic/libraries/architecture/datastore), [DocumentFile](https://developer.android.com/reference/androidx/documentfile/provider/DocumentFile) (Storage Access Framework), MediaStore |
| **Images and video** | [Coil 3](https://coil-kt.github.io/coil/), [Media3 ExoPlayer](https://developer.android.com/media/media3/exoplayer) |
| **Background work** | [WorkManager](https://developer.android.com/topic/libraries/architecture/workmanager) and a `dataSync` foreground service |
| **Analytics** | Firebase Analytics, Crashlytics and Mixpanel behind a single `AnalyticsTracker`, all of which users can opt out of |
| **Feature flags** | Firebase Remote Config and A/B Testing, behind a `FeatureFlags` interface |
| **Other** | Splash Screen API, per-app language (`AppCompatDelegate`) |
| **Build** | AGP 9.5, Gradle 9.9, version catalog, KSP |

## Architecture

The code lives in one module, organised into feature packages:

```
com.breens.whatsappstatussaver
├── core/          shared building blocks
│   ├── access/    which status folders exist and which ones the user has granted (StatusAccess)
│   ├── statuses/  reading statuses from the granted folders
│   ├── save/      saving to MediaStore
│   ├── share/     sharing through the system share sheet
│   ├── seen/      what the user has already opened (the NEW badge)
│   ├── analytics/ AnalyticsTracker and its Firebase and Mixpanel back ends
│   └── design/    theme and shared Compose components
├── onboarding/    first launch and folder access
├── statuses/      the Photos and Videos grids
├── viewer/        the full-screen viewer
├── saved/         the Saved tab
├── settings/      theme, notifications, battery help, language and storage
├── watcher/       new-status detection and notifications
├── navigation/    MainActivity and the nav graph
└── di/            Hilt modules
```

Each screen has a `ViewModel` that exposes its UI state as `StateFlow`. Repositories hide where data comes from: the Storage Access Framework for statuses, MediaStore for saved files, and DataStore for preferences.

**How new statuses are detected.** A 15-minute `PeriodicWorkRequest` and a live foreground service both call `StatusWatcher.check()`. It compares the granted folders with a snapshot of file names and posts a notification for anything new. The live watch keeps a `queryChildDocuments` cursor open for each folder, because the storage provider only reports changes while a query is open. On Android 7–9 it uses a `FileObserver`.

## Building

**Requirements**
- JDK 17
- An Android Studio version that supports **AGP 9.5** (older versions refuse to sync the project, but the command line still works)
- Android SDK 37

```bash
git clone https://github.com/breezybreens/Whatsapp-Status-Saver.git
cd Whatsapp-Status-Saver
./gradlew assembleDebug        # build
./gradlew testDebugUnitTest    # unit tests
./gradlew lintDebug            # lint
./gradlew spotlessApply        # format the code
```

**Firebase is optional.** The config files aren't in the repo. Each build type reads its own project: `app/src/debug/google-services.json` (dev) and `app/src/release/google-services.json` (prod). A debug build without a config skips Firebase Analytics and Crashlytics and works normally. Debug builds use the package `com.breens.whatsappstatussaver.debug` and the name "Status Saver Dev", so they install next to the Play Store app. To use your own Firebase project, register that package, download the file from the Firebase console and put it in `app/src/debug/`. Release builds won't build without the prod config.

**New-status notifications** are switched on remotely by the Firebase Remote Config parameter `status_watcher_enabled`, which also runs their A/B test. The in-app default is on in debug builds and off in release builds, and builds without Firebase use the default.

**Optional settings** (in `local.properties`, as Gradle properties or as environment variables):

| Key | What it does |
|---|---|
| `MIXPANEL_TOKEN_DEBUG` / `MIXPANEL_TOKEN` | Mixpanel tokens for debug and release builds. Leave them blank to turn Mixpanel off. |
| `UPLOAD_KEYSTORE_FILE`, `UPLOAD_KEYSTORE_PASSWORD`, `UPLOAD_KEY_ALIAS`, `UPLOAD_KEY_PASSWORD` | The Play upload key that signs release builds. Without them a release build is unsigned. Only the maintainer needs them. |

## Privacy

- Photos and videos never leave your phone. On Android 10+ the app reads only the status folders you grant it (Android 7–9 use the storage permission). It doesn't request `READ_MEDIA_*` permissions or use Accessibility.
- Usage analytics and crash reports are anonymous and can be turned off in **Settings › Share anonymous usage data**.
- The full details are in the [privacy policy](https://breezybreens.github.io/statuses-saver-privacy/).

## Security

Please report security problems privately, as described in [SECURITY.md](SECURITY.md), rather than in a public issue.

## Contributing

Issues and pull requests are welcome. The Spanish, Portuguese, Hindi and Swahili translations are drafts, so reviews from native speakers help a lot. See [CONTRIBUTING.md](CONTRIBUTING.md) for the workflow, pull request titles and code style.

## Acknowledgements

- [Jenga](https://github.com/joelkanyi/jenga) by Joel Kanyi, the design system behind the 2.0 UI
- [Yogesh Paliyal](https://github.com/yogeshpaliyal), for Material 3 and URI permission fixes

## Disclaimer

Statuses Saver is an independent app. It isn't affiliated with, endorsed by or sponsored by WhatsApp LLC or Meta Platforms, Inc. "WhatsApp" is a trademark of WhatsApp LLC.

## License

Apache License 2.0: see [LICENSE](LICENSE).

```
Copyright 2024 BreensMbaka

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```
