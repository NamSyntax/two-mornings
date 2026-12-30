<h1 align="center"><img src="docs/two-mornings.svg" width="100%" alt="Two Mornings — Wake up somewhere new."></h1>

<p align="center">
  <a href="https://github.com/NamSyntax/two-mornings/releases/tag/v1.0.0"><strong>Get the APK</strong></a> &nbsp; · &nbsp;
  <a href="https://github.com/NamSyntax/two-mornings/releases/download/v1.0.0/two-mornings-walkthrough.mp4">Watch the walkthrough</a> &nbsp; · &nbsp;
  <a href="#run-locally">Run locally</a> &nbsp; · &nbsp;
  <a href="#architecture">Architecture</a> &nbsp; · &nbsp;
  <a href="#project-history">Project history</a>
</p>

**You reach Da Lat at 6 AM. Would you pay 200,000 ₫ more to drop off your bags two hours earlier?**

Two Mornings lets you compare weekend stays, request a room and switch to the host’s account to approve it, all on one Android phone.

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

Install the [debug APK](https://github.com/NamSyntax/two-mornings/releases/tag/v1.0.0) on Android 8.0 or later. The release includes a SHA-256 checksum and a captioned video. **Practice** works offline with three fictional properties. It needs no sign-up or API keys and makes no real bookings or payments.

Keep the default dates, Friday to Sunday, for two guests in one room. Save **Pine Veranda** and **Market House**, tap the heart in the header and choose **Compare stays**.

| On arrival | Pine Veranda | Market House |
| --- | --- | --- |
| Earliest bag drop | **6 AM** | **8 AM** |
| Check-in | 2 PM | 1 PM |
| Getting there | A 150 m uphill walk | Taxi to the lobby, then a lift |
| Two nights including tax and fees | **1,680,000 ₫** | **1,480,000 ₫** |

Pine Veranda takes your bags right away, if you’re willing to carry them up the hill. Open **Price details** to see the nightly rates and the 80,000 ₫ cleaning fee.

### Try both sides of a booking

1. At Pine Veranda, tap **Request to book** and choose **Traveler**. Accept the terms, tap **Send request** and note the request ID.
2. Under **Account**, switch to **Pine & Market host**. In **Host → Inbox**, find that ID and approve the request. Check both dates in **Calendar**.
3. Switch back to **Traveler**. In **Trips**, find the same ID and cancel the booking before midnight at the start of check-in day.

A pending request holds the price for up to 24 hours. **Only approval reserves the room.**

| Pine Veranda | Friday rooms left | Saturday rooms left |
| --- | ---: | ---: |
| Request pending | 1 | 1 |
| Host approves | 0 | 0 |
| Traveler cancels | 1 | 1 |

To try a review, open the completed Market House stay in **Trips**. Did the hotel take your bags when it said it would?

[Three-minute presentation guide](docs/WALKTHROUGH.md) · [Two-device rehearsal](docs/TWO_DEVICES.md) · [Product roadmap and review rubric](docs/ROADMAP.md)

## Run locally

Use **JDK 17**, Android SDK Platform **37.2** and Build Tools **36.0.0**. Set `JAVA_HOME` and `ANDROID_HOME`, add Android platform tools to your path and connect a phone or start an emulator. The first build downloads Gradle and its dependencies.

```sh
git clone https://github.com/NamSyntax/two-mornings.git
cd two-mornings
./gradlew assembleDebug installDebug
```

Open **Two Mornings** on the device. The APK is in `app/build/outputs/apk/debug/app-debug.apk`. On Windows use `gradlew.bat` in place of `./gradlew`. In Android Studio, open the repository root and run **app**.

### Share a calendar with another device

Practice bookings stay on the device. To try a new booking across two devices, install the debug APK on both. From the repository root, start Ktor and a temporary PostgreSQL 18 container with Bash, OpenSSL and Podman. For Docker, prefix the command with `CONTAINER_ENGINE=docker`.

```sh
./server/run-demo.sh
```

In another terminal, check for `{"status":"ok"}`. Replace `GUEST_SERIAL` and `HOST_SERIAL` with the IDs from `adb devices` to [forward port 8080](server/README.md#run-a-two-device-demo).

```sh
curl -fsS http://127.0.0.1:8080/health
adb devices
adb -s GUEST_SERIAL reverse tcp:8080 tcp:8080
adb -s HOST_SERIAL reverse tcp:8080 tcp:8080
```

Choose **Account → Local API** on both devices. Use **Traveler** on one and **Pine & Market host** on the other. Watch the traveler’s receipt change to **Confirmed** when the host approves the matching ID. Press Ctrl+C in the server terminal to discard the demo database.

| Mode | Where booking data lives | What it needs |
| --- | --- | --- |
| Practice | Room on one device | The APK alone |
| Local API | PostgreSQL shared by the debug apps | [Local server and demo profiles](server/README.md) |
| Connected | A dedicated PostgreSQL database behind an HTTPS API | [Firebase Authentication and server setup](docs/OPERATIONS.md) |

## Architecture

The guest and host screens share a [booking interface](app/src/main/kotlin/dev/namsyntax/twomornings/booking/BookingGateway.kt). In Practice, a [local ledger](app/src/main/kotlin/dev/namsyntax/twomornings/booking/PracticeBook.kt) tracks both sides. With the API, Ktor checks each request against PostgreSQL. Android and Ktor use the same [Kotlin pricing rules](shared/src/main/kotlin/dev/namsyntax/twomornings/booking/Pricing.kt).

![Guest and host screens, Android view models, Room, Firebase Authentication, Ktor and PostgreSQL](docs/architecture.svg)

<p align="center">
  <a href="docs/architecture.excalidraw">Editable Excalidraw diagram</a> &nbsp; · &nbsp;
  <a href="server/src/main/resources/schema.sql">Database schema</a> &nbsp; · &nbsp;
  <a href="server/README.md#http-contract">HTTP contract</a>
</p>

- **The host changes the rate or bag drop time.** Review a fresh quote before sending your request. If the response gets lost, retrying with the same key returns the existing trip.
- **Two guests want the last room.** The [approval transaction](server/src/main/kotlin/dev/namsyntax/twomornings/server/Trips.kt) locks nights in date order. Only one approval can reserve both nights. See the [competing requests test](server/src/test/kotlin/dev/namsyntax/twomornings/server/BookingIntegrationTest.kt).
- **You lose your connection.** The [Room cache](app/src/main/kotlin/dev/namsyntax/twomornings/booking/TripCache.kt) keeps the last synced receipt and its timestamp. You can still read it offline. Reconnect before canceling.

## Verification

Run these from the repository root. Connect a device for `connectedDebugAndroidTest`. The server suite starts its own PostgreSQL instance and needs a non-root user. It runs without an Android SDK or Firebase credentials.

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

I built **UTH Booking** in 2024 as my individual project for the **Graduation Internship** course in my final year at university. For **Two Mornings**, I later rewrote the app in Kotlin with Jetpack Compose and added a shared booking service for guests and hosts.

The [legacy project](legacy/) retains the original Java, XML and Firebase implementation for reference. It is excluded from the active Gradle build. Do not use real accounts with the historical app.

| Milestone | Snapshot |
| --- | --- |
| [`uth-booking-2024`](https://github.com/NamSyntax/two-mornings/tree/uth-booking-2024) | Original June 2024 coursework |
| [`uth-booking-v1`](https://github.com/NamSyntax/two-mornings/tree/uth-booking-v1) | UTH Booking after the README and IDE cleanup |
| [`v0.1.0`](https://github.com/NamSyntax/two-mornings/tree/v0.1.0) | Two Mornings, the first offline Android demo |
| [`v1.0.0`](https://github.com/NamSyntax/two-mornings/releases/tag/v1.0.0) | Two Mornings with guest and host bookings |

To inspect the original in a separate directory, run the following commands.

```sh
git fetch origin --tags
git worktree add --detach ../uth-booking-2024 uth-booking-2024
```

**Author** [NamSyntax](https://github.com/NamSyntax) · [namsyntax@gmail.com](mailto:namsyntax@gmail.com) · **Student ID** `20H1120232`
