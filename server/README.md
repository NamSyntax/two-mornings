# Two Mornings booking API

Two guests can request Pine Veranda’s last room for the same weekend. What happens if the host approves both requests at once? The [approval transaction](src/main/kotlin/dev/namsyntax/twomornings/server/Trips.kt) reserves both nights for one guest. The other request stays pending.

Ktor serves the shared calendar and booking history from PostgreSQL. The API and Android app use the same [JSON contracts](../shared/src/main/kotlin/dev/namsyntax/twomornings/booking/Contracts.kt) and [pricing rules](../shared/src/main/kotlin/dev/namsyntax/twomornings/booking/Pricing.kt).

Run the commands below at the repository root with `JAVA_HOME` set to JDK 17. The server is an independent Gradle build using the repository wrapper. It requires no Android SDK.

## Run a two-device demo

Install Bash, OpenSSL and Podman, then start the server in a dedicated terminal.

```sh
./server/run-demo.sh
```

For Docker, use `CONTAINER_ENGINE=docker ./server/run-demo.sh`. The script starts PostgreSQL 18 with a generated password on a random loopback port. Ktor listens on `127.0.0.1:8080`. **Stopping the script discards the container and all demo bookings.** Keep the terminal open while testing.

In a second terminal, check the service and set up each connected Android device. Substitute the serials printed by ADB.

```sh
curl -fsS http://127.0.0.1:8080/health
curl -fsS -H 'Authorization: Bearer demo-host' http://127.0.0.1:8080/v1/me
adb devices
adb -s GUEST_SERIAL reverse tcp:8080 tcp:8080
adb -s HOST_SERIAL reverse tcp:8080 tcp:8080
```

Expect `{"status":"ok"}` from `/health` and the property IDs `pine` and `market` from `/v1/me`. In the [Android debug app](../README.md#run-locally), select **Account → Local API** on both devices. The profiles below work only with demo authentication.

| Bearer value | Profile in the app | Properties managed |
| --- | --- | --- |
| `demo-guest` | Traveler | None |
| `demo-guest-2` | Second traveler | None |
| `demo-host` | Pine & Market host | Pine Veranda (`pine`), Market House (`market`) |
| `demo-host-2` | Fern Cottage host | Fern Cottage (`garden`) |

1. As **Traveler**, request Pine Veranda for a future Friday and Saturday. Expect a pending trip for VND 1,680,000.
2. As **Pine & Market host**, open **Host → Inbox**. Compare the trip ID and total, then approve the request.
3. Refresh the guest's trips. Both screens should show the same confirmed trip. The two nights at Pine Veranda should be unavailable.
4. Cancel before the check-in date. Refresh availability to see one room available again on both nights.

To test competing requests, let both guests request the same two nights before the host approves either one. Only the first approval succeeds. A failed approval leaves the other request pending for rejection, withdrawal or expiry.

Run `adb -s SERIAL reverse --remove tcp:8080` for each device, replacing `SERIAL` with its ID. Press Ctrl+C in the server terminal to stop Ktor and discard the demo database.

## Run automated tests

```sh
./gradlew -p server clean test
```

The tests run as a non-root user. Zonky starts a temporary PostgreSQL 18 process on an available port, independent of the running demo and all database environment variables. The first run downloads native binaries from Maven Central. A writable, executable temporary directory is required. No Firebase account, Podman or ADB is involved.

- [BookingIntegrationTest](src/test/kotlin/dev/namsyntax/twomornings/server/BookingIntegrationTest.kt) uses two independent JDBC connections to race approvals, cancellations and retries. An injected clock advances through quote expiry, local midnight, the host deadline and checkout.
- [ApiIntegrationTest](src/test/kotlin/dev/namsyntax/twomornings/server/ApiIntegrationTest.kt) exercises Ktor routes against PostgreSQL, including cross-account isolation, host permissions, calendar edits, request transitions and reviews.
- [SharedContractTest](src/test/kotlin/dev/namsyntax/twomornings/server/SharedContractTest.kt) verifies the quote terms, nightly calculations, dates and 64-bit VND amounts shared with Android.

Open `server/build/reports/tests/test/index.html` after running the suite.

## Configure persistent storage and identity

Use a dedicated PostgreSQL database. The application role needs permission to create the [schema](src/main/resources/schema.sql) at startup and read and write these tables. Subsequent starts preserve host edits and trip history. Use a separate database per identity provider and Firebase project. The server refuses to reuse a database bound to another provider.

| Environment variable | Meaning |
| --- | --- |
| `TM_DB_URL` | JDBC URL, for example `jdbc:postgresql://127.0.0.1:5432/twomornings`. For a remote database use TLS with certificate and hostname verification. |
| `TM_DB_USER`, `TM_DB_PASSWORD` | Database credentials provided by the runtime |
| `TM_DEMO` | Only the exact value `true` enables the four simulated identities. Leave unset for Firebase. |
| `TM_FIREBASE_PROJECT` | Firebase project ID required in Firebase mode |
| `TM_PINE_OWNER`, `TM_MARKET_OWNER`, `TM_GARDEN_OWNER` | Verified Firebase UIDs assigned to each property in Firebase mode. Ownership is applied on every startup. |

In Firebase mode, configure [Application Default Credentials](https://firebase.google.com/docs/admin/setup#initialize_the_sdk_in_non-google_environments) outside this repository. Use the same Firebase project as the Android client. The API checks [Firebase ID tokens](https://firebase.google.com/docs/auth/admin/verify-id-tokens) and [revocation](https://firebase.google.com/docs/auth/admin/manage-sessions#detect_id_token_revocation) with the Admin SDK. No demo token fallback is available. The server rejects Firebase emulator configuration in this mode.

```sh
./gradlew -p server run
```

For network deployment, place a TLS reverse proxy on the same host as the loopback listener. Forward the Authorization header and keep credentials, tokens, request bodies and guest details out of logs. Expose only the HTTPS endpoint. Never publish the demo listener.

## HTTP contract

Send JSON using `Content-Type: application/json`. The request body limit is 16 KiB. Authenticated routes require `Authorization: Bearer TOKEN`. Times are epoch milliseconds. Dates are ISO local dates in `Asia/Ho_Chi_Minh`. Prices are whole VND, tax included, payable at the property.

| Route | Access | Input and output |
| --- | --- | --- |
| `GET /health` | Public | Database readiness |
| `GET /v1/calendar?from=YYYY-MM-DD&days=N` | Public | 1–180 days from the rolling 180-night window, as a flat array of `Night` |
| `GET /v1/me` | Signed in | `Account` with owner property IDs |
| `PUT /v1/calendar` | Property owner | `NightEdit` → `Night` with server-held remaining rooms |
| `POST /v1/quotes` | Signed in | `QuoteInput` → `Quote` |
| `POST /v1/trips` | Quote owner | `RequestInput` containing `quoteId` and a unique `key` → `Trip` |
| `GET /v1/trips` | Signed in | The caller's trips, newest first |
| `GET /v1/host` | Signed in | Trips at owned properties, pending first by deadline |
| `POST /v1/trips/{id}/approve` or `/reject` | Property owner | Empty body → `Trip` |
| `POST /v1/trips/{id}/withdraw` or `/cancel` | Trip guest | Empty body → `Trip` |
| `POST /v1/trips/{id}/review` | Trip guest | `ReviewInput` → completed `Trip` with review |

Success returns HTTP 200. Errors include a JSON `message`. Invalid fields return 400, missing or invalid identity 401, forbidden operations 403, missing records 404 and state or availability conflicts 409. A changed price or arrival policy requires a fresh quote and guest consent. A request body over 16 KiB returns 413. If `/health` returns 503, check the database connection.

### Booking rules

- Each stay currently has one unit type. Pine Veranda offers one room for two, Market House three rooms for two each and Fern Cottage one whole home for five. Guests may book 1–14 nights and 1–3 rooms for 1–6 people, subject to capacity. The checkout date consumes no inventory.
- A quote lasts ten minutes at most. The guest must submit it before check-in starts. A successful request preserves the agreed nightly rates and cleaning fee. Save its request key and reuse it after a network failure. A caller and key pair identifies exactly one request.
- A pending request holds no rooms. It expires after 24 hours or at scheduled check-in, whichever comes first. A host may reject it, and its guest may withdraw it.
- Approval locks the trip and then its inventory rows in ascending date order. Every night must exist, remain open and have enough rooms. The same transaction records each allocation and confirms the trip. A later rate edit cannot reprice an accepted request.
- Guests can cancel a confirmed trip before local midnight at the start of check-in day. The cancellation transaction releases each allocation once. A host block remains in force across cancellation.
- Checkout at local noon completes the trip. One review per completed trip records a star rating, whether luggage storage matched the listing and an optional comment. The guest and property owner can see it.
- A server task runs every 15 seconds and at startup. It expires requests, completes trips, extends the calendar and removes unused quotes older than one day past expiry. State transitions and their actors are recorded in `trip_events`.

The catalog is simulated, and each property uses one guest policy per arrival date. Production operation would also require versioned database migrations, backups, rate limits, managed credentials, monitoring and a tested deployment process.
