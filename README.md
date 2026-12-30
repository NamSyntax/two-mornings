<h1 align="center"><img src="docs/two-mornings.svg" width="100%" alt="Two Mornings — Wake up somewhere new."></h1>

<p align="center">
  <a href="#try-the-demo">Try the demo</a> &nbsp; · &nbsp;
  <a href="#run-locally">Run locally</a> &nbsp; · &nbsp;
  <a href="#architecture">Architecture</a> &nbsp; · &nbsp;
  <a href="docs/ROADMAP.md">Roadmap</a> &nbsp; · &nbsp;
  <a href="#project-history">Project history</a>
</p>

**Your bus arrives in Da Lat at 6 AM. Check-in is at 2 PM. Where do you leave your bags?**

Two Mornings is a native Android app for finding hotels and homestays in Vietnam. Compare when you can drop off your bags, when you can get into your room and how much the whole weekend will cost.

<p align="center">
  <img src="docs/screenshots/explore.webp" width="31%" alt="Explore stays in Da Lat by name, neighborhood or property type">
  <picture>
    <source media="(prefers-reduced-motion: reduce)" srcset="docs/screenshots/arrival.webp">
    <img src="docs/screenshots/demo.gif" width="31%" alt="Changing arrival time, saving Market House and checking its price in dark mode">
  </picture>
  <img src="docs/screenshots/price.webp" width="31%" alt="Fern Cottage price breakdown for two nights, including the cleaning fee">
</p>
<p align="center">
  <sub>Captured on a Pixel 7 emulator running Android 16 &nbsp; · &nbsp;
  <a href="docs/screenshots/demo.gif">Watch the 10-second demo</a> &nbsp; · &nbsp;
  <a href="docs/screenshots/arrival.webp">View the still frame</a></sub>
</p>

## Try the demo

Pine Veranda can take your bags right away. Market House opens storage at 8 AM and costs VND 200,000 less for the weekend. **What are two extra hours of exploring worth to you?**

1. Search for `Da Lat` or `Đà Lạt` and filter by property type.
2. Tap a heart to save a stay. The heart in the header opens your shortlist.
3. Open a stay and change the arrival time under **Your first morning**. Compare bag drop with room check-in.
4. Open **Price details** to see both nights, the cleaning fee and the total for two guests.

**Phase 1 runs offline.** Explore three fictional stays with sample rates for two guests and two nights. No sign-in, API key or Firebase setup is required. Android can restore your shortlist with the current task. Starting a new task starts a new session. Date selection, live inventory, reservations and payments are planned work.

## Run locally

Use a JDK 17 installation, Android SDK Platform 37.2 and Android SDK Build Tools 36.0.0. The app runs on Android 8.0 (API 26) or later. The first build needs internet access to download the Gradle distribution and dependencies.

```sh
git clone https://github.com/NamSyntax/two-mornings.git
cd two-mornings
```

Open the repository root in Android Studio, select the **app** run configuration and choose a device. For a terminal build, set `JAVA_HOME` and `ANDROID_HOME` and run the following commands. On Windows, use `gradlew.bat` in place of `./gradlew`.

```sh
./gradlew assembleDebug
./gradlew installDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Installation requires a running emulator or connected Android device.

### Verification

```sh
./gradlew testDebugUnitTest lintDebug
./gradlew connectedDebugAndroidTest
```

The first command runs the [local tests](app/src/test/kotlin/dev/namsyntax/twomornings) and Android Lint. The second runs the [Compose UI tests](app/src/androidTest/kotlin/dev/namsyntax/twomornings/GuestJourneyTest.kt) on a device. Reports are written under `app/build/reports/`.

The [Android workflow](.github/workflows/android.yml) builds the debug APK, runs local checks and exercises the guest journey on an Android 16 emulator. Open a [successful run](https://github.com/NamSyntax/two-mornings/actions/workflows/android.yml) to download the `two-mornings-debug` APK and `android-reports` artifacts. GitHub retains them for seven days.

## Architecture

One activity hosts the Compose UI. Screens send actions to `ExploreViewModel` and collect immutable state through `StateFlow`. The view model restores small values such as query text, arrival hour and stay IDs through `SavedStateHandle`. Prices and arrival rules live in the model, separate from UI formatting.

![Two Mornings Android architecture](docs/architecture.svg)

[Editable Excalidraw source](docs/architecture.excalidraw) · [Product roadmap](docs/ROADMAP.md) · [Field study guide](docs/RESEARCH.md)

| Component | Implementation |
| --- | --- |
| Interface | Jetpack Compose, Material 3, Coil, light and dark themes |
| State | AndroidX ViewModel, Kotlin coroutines, lifecycle-aware collection |
| Data | [StayRepository](app/src/main/kotlin/dev/namsyntax/twomornings/data/StayRepository.kt) with an in-memory [demo catalog](app/src/main/kotlin/dev/namsyntax/twomornings/data/DemoStayRepository.kt) |
| Toolchain | Kotlin 2.5.0, Android Gradle Plugin 9.5.3, Gradle 9.9.4, JDK 17 |
| Android | Minimum API 26, target API 37, compile SDK 37.2 |

Find library versions in the [version catalog](gradle/libs.versions.toml). The app bundles [Lora](docs/licenses/lora-OFL.txt) and [Be Vietnam Pro](docs/licenses/bevietnampro-OFL.txt) under the SIL Open Font License. All [demo photographs](docs/PHOTOGRAPHY.md) are AI-generated illustrations of fictional properties.

## Project history

I originally built **UTH Booking** in 2024 as an individual project for the **Graduation Internship** course in my final year at university. Two Mornings continues that work with a new product identity, an offline guest experience and a Kotlin codebase.

The [legacy project](legacy/) retains the original Java, XML and Firebase implementation for reference. It is excluded from the active Gradle build. Do not use real accounts with the historical app.

| Milestone | Snapshot |
| --- | --- |
| [`uth-booking-2024`](https://github.com/NamSyntax/two-mornings/tree/uth-booking-2024) | Original June 2024 coursework |
| [`uth-booking-v1`](https://github.com/NamSyntax/two-mornings/tree/uth-booking-v1) | UTH Booking after the README and IDE cleanup |
| [`v0.1.0`](https://github.com/NamSyntax/two-mornings/tree/v0.1.0) | Two Mornings, the first offline Android demo |

To inspect the original in a separate directory, run the following commands.

```sh
git fetch origin --tags
git worktree add --detach ../uth-booking-2024 uth-booking-2024
```

## Author

**NamSyntax** · [namsyntax@gmail.com](mailto:namsyntax@gmail.com)
