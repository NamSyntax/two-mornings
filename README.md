<h1 align="center"><img src="docs/two-mornings.svg" width="100%" alt="Two Mornings — Wake up somewhere new."></h1>

<p align="center">
  <a href="https://github.com/NamSyntax/two-mornings/releases/tag/v1.0.0"><strong>Get the APK</strong></a> &nbsp; · &nbsp;
  <a href="https://github.com/NamSyntax/two-mornings/releases/download/v1.0.0/two-mornings-walkthrough.mp4">Watch the walkthrough</a> &nbsp; · &nbsp;
  <a href="#run-locally">Run locally</a> &nbsp; · &nbsp;
  <a href="#architecture">Architecture</a> &nbsp; · &nbsp;
  <a href="#project-history">Project history</a>
</p>

**Your bus arrives in Da Lat at 6 AM. Check-in is at 2 PM. Where do you leave your bags?**

Two Mornings helps travelers choose hotels and homestays in Vietnam. Compare the walk to the door, the first hour you can leave your bags and the price for everyone. Send a request, get a decision from the host and keep the receipt on your phone for the ride up the mountain.

<p align="center">
  <img src="docs/screenshots/explore.webp" width="31%" alt="Explore stays in Da Lat by name, neighborhood or property type">
  <picture>
    <source media="(prefers-reduced-motion: reduce)" srcset="docs/screenshots/arrival.webp">
    <img src="docs/screenshots/demo.gif" width="31%" alt="Saving a stay, reviewing the price, sending a request and seeing the pending receipt">
  </picture>
  <img src="docs/screenshots/price.webp" width="31%" alt="Fern Cottage price breakdown for two nights, including the cleaning fee">
</p>
<p align="center">
  <sub>Captured on a Pixel 7 emulator running Android 16 &nbsp; · &nbsp;
  <a href="docs/screenshots/demo.gif">Watch the 10-second demo</a> &nbsp; · &nbsp;
  <a href="docs/screenshots/arrival.webp">View the still frame</a></sub>
</p>

## A weekend in Da Lat

Two guests, one room, Friday to Sunday. You have VND 2 million and a morning to explore.

| | Pine Veranda | Market House |
| --- | --- | --- |
| First bag drop | **6 AM** · right away | **8 AM** · two hours to wait |
| Room access | 2 PM | 1 PM |
| Getting there | A 150 m uphill walk | Taxi to the lobby, then a lift |
| Two nights including tax and fees | **1,680,000 ₫** | **1,480,000 ₫** |

**What are two extra hours without your suitcases worth?** Save both places and choose **Compare stays**. Change your arrival time, try a different weekend or set a maximum total for the whole group.

### Try both sides of a booking

The [course edition](https://github.com/NamSyntax/two-mornings/releases/tag/v1.0.0) includes a debug APK, a SHA-256 checksum and a captioned video. Open the APK on Android 8.0 or later. **Practice works offline** with three fictional properties. No keys or account setup are required. The app simulates payment at the property and makes no real reservations.

1. **As the guest**, open Pine Veranda and tap **Request to book**. Choose **Traveler**. Check the nightly prices, accept the terms and send your request.
2. **Read the receipt.** The host has up to 24 hours to reply. A pending request protects the price. It leaves the room available until approval.
3. **As the host**, go back and switch to **Pine & Market host** under **Account**. Open **Host → Inbox** and approve the matching ID. Inspect the two nights in **Calendar**.
4. **Back as Traveler**, open **Trips**. Check the confirmation and cancel before check-in day to release the room. Open the completed Market House example to review how bag drop went.

[Three-minute presentation guide](docs/WALKTHROUGH.md) · [Two-device rehearsal](docs/TWO_DEVICES.md) · [Product roadmap and review rubric](docs/ROADMAP.md)

## Run locally

Use **JDK 17**, Android SDK Platform **37.2** and Build Tools **36.0.0**. Set `JAVA_HOME` and `ANDROID_HOME`, put Android platform tools on your path and connect a device. The first build downloads Gradle and its dependencies.

```sh
git clone https://github.com/NamSyntax/two-mornings.git
cd two-mornings
./gradlew assembleDebug installDebug
```

Open the repository root in Android Studio and run **app**, or install the built APK from `app/build/outputs/apk/debug/app-debug.apk`. On Windows use `gradlew.bat` in place of `./gradlew`.

### Share a calendar with another device

Start Ktor and a temporary PostgreSQL 18 container with Bash, OpenSSL and Podman. For Docker, prefix the command with `CONTAINER_ENGINE=docker`.

```sh
./server/run-demo.sh
```

Leave that terminal open. In another one, check the service and forward the port for each device. Replace the example serials with those printed by ADB.

```sh
curl -fsS http://127.0.0.1:8080/health
adb devices
adb -s emulator-5588 reverse tcp:8080 tcp:8080
adb -s emulator-5586 reverse tcp:8080 tcp:8080
```

Choose **Account → Local API** in both debug apps. Use **Traveler** on one and **Pine & Market host** on the other. Keep the same request ID in view as the host approves. Stop the server with Ctrl+C to discard this demo database.

| Mode | Where booking data lives | What it needs |
| --- | --- | --- |
| Practice | Room on one device | The APK alone |
| Local API | PostgreSQL shared by the debug apps | [Local server and demo profiles](server/README.md) |
| Connected | A dedicated PostgreSQL database behind an HTTPS API | [Firebase Authentication and server setup](docs/OPERATIONS.md) |

## Architecture

A single Android activity hosts Jetpack Compose and Material 3. The two view models separate trip planning from account and reservation state. Both the app and the Ktor API compile the same [Kotlin contracts and price rules](shared/src/main/kotlin/dev/namsyntax/twomornings/booking).

![Guest and host screens, Android view models, Room, Firebase Authentication, Ktor and PostgreSQL](docs/architecture.svg)

<p align="center">
  <a href="docs/architecture.excalidraw">Editable Excalidraw diagram</a> &nbsp; · &nbsp;
  <a href="server/src/main/resources/schema.sql">Database schema</a> &nbsp; · &nbsp;
  <a href="server/README.md#http-contract">HTTP contract</a>
</p>

- **A quote belongs to one guest.** If the nightly rate or arrival policy changes before submission, the guest reviews a new quote. Retrying a request with the same key returns the original trip.
- **Approval reserves every night together.** PostgreSQL locks nights in date order. Two hosts approving competing requests cannot both allocate the last room. A cancellation releases those nights once.
- **A receipt travels with the guest.** Room caches the last synchronized trips and their update time. Without a connection, remote receipts remain readable and booking actions wait until the guest reconnects.

## Verification

Run the following from the repository root. The Android device tests need an emulator or phone. The server suite starts an isolated PostgreSQL instance as a non-root user and needs no Android SDK or Firebase credentials.

```sh
./gradlew testDebugUnitTest
./gradlew --max-workers=1 lintDebug
./gradlew connectedDebugAndroidTest
./gradlew -p server test installDist
```

| Check | Evidence |
| --- | --- |
| Android unit tests | [Search state, pricing and the practice ledger](app/src/test/kotlin/dev/namsyntax/twomornings) |
| Compose on Android 16 | [Filtering, comparison, sign-in, receipts, host calendar and reviews](app/src/androidTest/kotlin/dev/namsyntax/twomornings) |
| API and database | [Ownership, expiry, retries, concurrent approvals and cancellation](server/src/test/kotlin/dev/namsyntax/twomornings/server) |
| Two emulators | [Confirm, disconnect, reopen a receipt and restore inventory](docs/TWO_DEVICES.md) |
| Performance | [Cold launch and scrolling measurements](docs/PERFORMANCE.md) |

[GitHub Actions](https://github.com/NamSyntax/two-mornings/actions/workflows/android.yml) runs Android and server checks in separate jobs. The [workflow](.github/workflows/android.yml) retains test reports and the debug APK for seven days. The [field study guide](docs/RESEARCH.md) covers questions that require feedback from travelers and hosts.

Find library versions in the [version catalog](gradle/libs.versions.toml). The app bundles [Lora](docs/licenses/lora-OFL.txt) and [Be Vietnam Pro](docs/licenses/bevietnampro-OFL.txt) under the SIL Open Font License. All [demo photographs](docs/PHOTOGRAPHY.md) are AI-generated illustrations of fictional properties.

## Project history

I originally built **UTH Booking** in 2024 as an individual project for the **Graduation Internship** course in my final year at university. Two Mornings continues that work with a new product identity, a Kotlin Android app and a booking service shared by guests and hosts.

The [legacy project](legacy/) retains the original Java, XML and Firebase implementation for reference. It is excluded from the active Gradle build. Do not use real accounts with the historical app.

| Milestone | Snapshot |
| --- | --- |
| [`uth-booking-2024`](https://github.com/NamSyntax/two-mornings/tree/uth-booking-2024) | Original June 2024 coursework |
| [`uth-booking-v1`](https://github.com/NamSyntax/two-mornings/tree/uth-booking-v1) | UTH Booking after the README and IDE cleanup |
| [`v0.1.0`](https://github.com/NamSyntax/two-mornings/tree/v0.1.0) | Two Mornings, the first offline Android demo |
| [`v1.0.0`](https://github.com/NamSyntax/two-mornings/releases/tag/v1.0.0) | Complete course edition with guest and host journeys |

To inspect the original in a separate directory, run the following commands.

```sh
git fetch origin --tags
git worktree add --detach ../uth-booking-2024 uth-booking-2024
```

## Author

**NamSyntax** · [namsyntax@gmail.com](mailto:namsyntax@gmail.com)
