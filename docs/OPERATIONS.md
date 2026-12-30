# Running the booking service

The course edition ships with fictional stays. The Android app can work independently, connect to a disposable local service or use a separately configured Firebase project and HTTPS API. All three modes use the same [date and price rules](../shared/src/main/kotlin/dev/namsyntax/twomornings/booking/Pricing.kt).

| Under Account | Identity | Reservation history | Availability |
| --- | --- | --- | --- |
| Practice | Four selectable profiles | Local Room database, including a completed example stay | Simulated on one device |
| Local API | Four test identities on a loopback connection | Disposable PostgreSQL database shared by all clients | Comes from Ktor, debug builds only |
| Connected | Email and password through Firebase Authentication | Persistent PostgreSQL database for one Firebase project | Comes from the configured HTTPS service |

Switching connections signs out the active account. Saved stays belong to the device and survive profile changes. The app removes the current remote account's cached snapshot on sign-out. A practice profile is a way to play both roles on the same device. Anyone with access to the app can select it.

## Local rehearsal

Run the [server quick start](../server/README.md#run-a-two-device-demo) before choosing Local API. The [two-device test](TWO_DEVICES.md) walks through confirmation, loss of connectivity and cancellation. This mode requires the debug build. The port is deliberately limited to loopback, with ADB reverse forwarding to the development computer.

If the app says it cannot reach the local server, check these in order.

1. Run `curl -fsS http://127.0.0.1:8080/health` on the computer. If it fails, check the server terminal and container engine.
2. Run `adb devices` and check `adb -s SERIAL reverse --list` for the correct device. Reapply `adb -s SERIAL reverse tcp:8080 tcp:8080` after reconnecting USB.
3. Select **Reconnect** in Account. Make sure both devices use Local API and different profiles.
4. If a fresh calendar is needed, stop the demo script and start it again. This discards that server's reservations. A subsequent successful refresh replaces the cached view.

## Connected mode

Use a dedicated test project. This configuration has no relationship to the Firebase project in the archived coursework.

1. Register the Android application ID `dev.namsyntax.twomornings` in Firebase. Enable email and password sign-in. Create the test host accounts and record their UIDs for the server.
2. Set up the [database, host assignments and Admin SDK](../server/README.md#configure-persistent-storage-and-identity). Leave `TM_DEMO` unset. The server project and Android project must match.
3. Expose Ktor behind HTTPS and check the public health route. Keep the database private. Never forward traffic to a server running with demo authentication.
4. Supply the following **client** values through environment variables or user-level Gradle properties, then rebuild the app. Gradle properties take precedence. These values are compiled into the APK. Keep database credentials, Admin SDK keys and signing material outside Android builds and version control.

| Android build property | Required value |
| --- | --- |
| `TM_API_URL` | HTTPS base URL of the service, without `/v1` |
| `TM_FIREBASE_PROJECT_ID` | Firebase project ID used by the API as `TM_FIREBASE_PROJECT` |
| `TM_FIREBASE_APP_ID` | Firebase Android app ID from the registered client |
| `TM_FIREBASE_API_KEY` | Firebase client API key for that application |

```sh
./gradlew assembleDebug
adb -s SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
```

Open **Account → Connected**. On a clean install the configured app selects this mode automatically. A missing client value or a URL without HTTPS hides the option. A build with no configuration opens in Practice.

### Acceptance checks with a test project

- Create a guest, sign out and back in, then request a password reset. Confirm delivery using a test mailbox.
- Submit a request and sign in on another device as the assigned owner. Check that the owner sees the request and a different host cannot edit that property.
- Verify a separate guest cannot see the new trip. Sign out, disconnect and check that the previous guest's receipt is unavailable.
- Confirm that a demo bearer token fails against this server. Revoke the test session and verify the next authenticated request fails.

The automated PostgreSQL tests exercise the authorization rules with test identities. These checks with a live identity provider require project credentials and a test mailbox.

## Release boundary

The packaged demonstration uses a debug signing key. For a distribution build, use `./gradlew assembleRelease` and configure signing separately. Keep the same signing identity across updates. The release variant excludes the local HTTP connection.

Before accepting real reservations, replace the sample listings with verified inventory, introduce versioned migrations, exercise a backup restore, configure abuse protection and monitoring, and validate cancellation and payment terms with the property owners. The app never collects payment details.
