# Two Mornings

*Wake up somewhere new.*

Two Mornings helps travelers choose small hotels and homestays in Vietnam. It starts with a question familiar to overnight bus passengers. **If I arrive at 6 a.m., what can I do with my bags before check-in?**

## Phase 1 · Offline Android demo

Two guests have a budget of VND 2 million for a weekend in Da Lat. They want a private room with a view. The [demo catalog](../app/src/main/kotlin/dev/namsyntax/twomornings/data/DemoStayRepository.kt) offers three fictional stays. Two illustrate why the cheapest room might cost the guests part of their morning.

| Two nights for two guests | Pine Veranda | Market House |
| --- | --- | --- |
| Room | Homestay with a private balcony facing the pines | Hotel with a city view and a lift |
| Luggage storage | From 6 a.m. | From 8 a.m. |
| Check-in | 2 p.m. | 1 p.m. |
| What to consider | A 150 m uphill walk with luggage | Early traffic near the market |
| Total in VND, including tax | 780,000 + 820,000 + 80,000 fee = **1,680,000** | 720,000 + 760,000 = **1,480,000** |

Market House saves the pair VND 200,000. Pine Veranda gives them two extra hours to explore without their bags. Change the arrival hour to see how the choice changes.

Guests can search by name or area, filter by stay type, save favorites, open details and inspect the price breakdown. All photos and offers ship with the app. The demo assumes two nights for two guests. It has no date picker, sign-in, live availability, reservation or payment. No guest interviews, host interviews or usability studies have been conducted.

### Current architecture

The [architecture diagram](architecture.svg) and its [editable Excalidraw source](architecture.excalidraw) cover Phase 1. A single Kotlin activity hosts Jetpack Compose and Material 3. [ExploreViewModel](../app/src/main/kotlin/dev/namsyntax/twomornings/explore/ExploreViewModel.kt) handles user events and emits `StateFlow<ExploreUiState>`. A `SavedStateHandle` restores filters, selected and saved IDs, and arrival time when Android restores the task. Favorites have no durable account storage yet.

The [app module](../app/build.gradle.kts) targets API 37 with a minimum of 26. The [version catalog](../gradle/libs.versions.toml) and [Gradle wrapper](../gradle/wrapper/gradle-wrapper.properties) pin the build tools. CI and [automated tests](../app/src/test/kotlin/dev/namsyntax/twomornings) support the offline build. Keep the demo runnable from a clean checkout without Firebase credentials.

## What to validate

These questions guide fieldwork on the trade-offs travelers make before check-in.

- **Trip length and budget.** Test a whole-trip budget and flexible dates with families.
- **Weekends.** Test a weekend shortcut alongside a full calendar.
- **Arrival policies.** [Dalat Palace](https://www.dalatpalacehotel.com/thong-tin-chung/) lists 2 p.m. check-in. [Terracotta Da Lat](https://dalat.terracottaresort.com/tin-tuc/chinh-sach-nhan-tra-phong-72.html) describes a possible 50% surcharge for early check-in between 6 a.m. and noon, subject to availability. Show luggage storage, room access and fees separately for each property.

Borrow familiar destination, date and guest controls from [Booking.com](https://www.booking.com/country/vn.html). [Airbnb’s upfront totals](https://news.airbnb.com/total-price-display-is-now-standard-globally) include fees before tax. Show the full amount including tax wherever available and identify any unknown charges. Adapt [Plum Guide’s Home Truths](https://www.plumguide.com/journal/plum-guide-vs-airbnb) into one practical caveat per listing. [Go2Joy](https://go2joy.vn/vi-vn) offers hourly and overnight stays. Two Mornings will price by night and use arrival time to help guests plan.

The name evokes a weekend away. Before release, test whether people can find it after hearing it once and whether they assume a two-night limit. Pair the name with “Hotels & homestays” in store listings. Trademark, domain and account availability remain unverified.

## Lessons from UTH Booking

The [original project](../legacy/app/src/main/AndroidManifest.xml) at `uth-booking-2024` contained 46 Java source files, 24 activities and 36 XML layouts. The [sign-up screen](../legacy/app/src/main/res/layout/activity_signup.xml#L145) called it UTH Booking. The findings below come from reading source code. The old APK and deployed Firebase configuration were outside the review.

| Risk | Evidence | Acceptance test for the replacement |
| --- | --- | --- |
| Password exposure | The client [compared passwords locally][password-check] and [saved them in preferences][local-login]. | No raw passwords in profiles, logs or device preferences. A guest cannot read another guest’s account. |
| Overbooking | The device [calculated totals][client-price] and [wrote bookings][new-booking] without a visible nightly inventory check. | Two concurrent approvals for the last room yield exactly one confirmation. |
| Wrong reservation | [A map keyed by hotel][booking-map] overwrote repeat stays. [Both lookup branches][lookup] returned the first entry. | Two trips to the same property open by distinct booking IDs after sorting. |
| Lost travel details | Search [parsed counts from display text][group] and checkout [assumed tomorrow][tomorrow]. | Dates and guest counts survive language changes, rotation and sign-in. |
| Misleading status | A [success message][success] represented a [pending request][pending]. [Expiry checks][expiry] used the phone clock. | Both devices agree on status. Requests expire even with both apps closed. |
| Maintenance | 23 files instantiated [FirebaseHelper][helper], which exceeded 1,200 lines. Tests covered [addition][addition] and [the package name][package]. | Exercise business rules independently and test each critical flow across API and UI. |

If the old Firebase project held real accounts, review [access rules](https://firebase.google.com/docs/rules/basics), restrict unauthorized access, arrange [verified password resets](https://firebase.google.com/docs/auth/android/manage-users) and remove plaintext copies. Never import old passwords into fixtures or profiles. The code alone cannot establish whether a breach occurred. See [OWASP password storage guidance](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html).

## Next phases · From discovery to booking

### Guest and host experience

1. **Find a stay.** Add dates, rooms, guests and a group budget. Filter by availability, capacity and total cost. Explain how a result matches preferences, such as a forest view or early luggage storage.
2. **Compare two saved places.** Use the same dates and party. Show private or shared bathrooms, access, arrival times and fees. Date each host-provided policy. If a detail is missing, prompt the guest to ask the host.
3. **Request a room.** Preserve selections through sign-in. Show a nightly breakdown, cancellation terms and payment at the property. Present the request ID, response deadline and “Pending approval. No room held yet.” Show confirmation only after server approval.
4. **Manage a property.** Give hosts an inbox ordered by deadline and a calendar for rates, blocked nights and policy exceptions. After checkout, ask guests whether luggage storage matched the listing.

### Technical design

Keep one Android module while feature packages can evolve independently. Follow [Android’s architecture guidance](https://developer.android.com/topic/architecture/recommendations). Pass IDs between screens, isolate pricing and date calculations, and replace the synchronous fixture lookup with an asynchronous repository before adding network access. Use [Room](https://developer.android.com/training/data-storage/room) for durable favorites and a timestamped copy of each trip. Require a live connection for booking actions.

Use a [Kotlin Ktor API](https://ktor.io/docs/server-create-a-new-project.html) with PostgreSQL as the sole authority for availability. This adds deployment and database work but makes multi-night transactions and concurrency tests explicit.

1. **Authorize each operation.** Use [Firebase Authentication](https://firebase.google.com/docs/auth/android/start). [Verify ID tokens](https://firebase.google.com/docs/auth/admin/verify-id-tokens) over HTTPS on the server and check ownership for each property or booking. Exclude credentials and personal contact details from logs.
2. **Model each night.** Store `Property → UnitType → InventoryNight`. Track capacity, sellable units, remaining units and 64-bit integer VND prices. Each request covers one unit type. An entire home has one unit. Use local dates in `[checkIn, checkOut)`. Missing nights block a quote.
3. **Quote and request.** Issue an expiring quote with taxes, fees and cancellation terms. Require renewed consent if the price changes before submission. Accept a quote ID and a [unique key per caller and operation](https://www.postgresql.org/docs/current/ddl-constraints.html) for safe retries. A pending request preserves its price until the deadline without consuming inventory.
4. **Confirm atomically.** In one transaction, lock the request and [lock nightly rows in date order](https://www.postgresql.org/docs/current/explicit-locking.html#LOCKING-ROWS). Recheck permission, state, deadline and quantities. Commit all allocations with confirmation or none. Enforce nonnegative remaining inventory.
5. **Close the trip.** Allow rejection, withdrawal and expiry. Return inventory exactly once on eligible cancellation. Record transitions and allow one review per completed booking.

## Delivery plan

Estimated effort for one Android developer working 12–15 hours per week, starting from Phase 1. The plan assumes simulated properties and payment at the property. Live partner operations, online payments, chat and itinerary planning remain outside this scope.

| Weeks | Deliverable | Evidence to proceed |
| --- | --- | --- |
| 1–2 | Build the offline demo, run CI and [interview five travelers and two hosts](RESEARCH.md). | Document actual arrival problems and which policies hosts can guarantee. |
| 3–5 | Prototype date selection, comparison and a simulated request. | Four of five participants finish unaided, explain the total and understand pending status. If arrival time rarely changes their choice, prioritize privacy and price. |
| 6–9 | Add authentication, quotes, host approval, cancellation and expiry. | Real PostgreSQL tests cover concurrent approvals, retries, adjacent dates and missing nights. |
| 10–12 | Add the host calendar, cached trips and reviews. | Two devices agree on booking ID and price. Repeating a cancellation restores inventory once. |
| 13–14 | Refine accessibility, performance and onboarding documentation. | Publish reproducible measurements, test steps and a three-minute walkthrough. |

## Proposed 100-point review

| Points | Area | Evidence |
| ---: | --- | --- |
| 30 | Booking correctness | Last-room contention, price changes, retries, date boundaries and cancellation tests |
| 20 | Product experience | Observed comparisons of time, access and price, with accurate understanding of booking status |
| 15 | Privacy and security | No stored raw passwords, denied cross-account reads and denied edits to another host’s property |
| 15 | Android architecture | Interchangeable repositories, restored state after process death and independent business logic tests |
| 10 | Interface quality | TalkBack, large text, light and dark themes, [large screens](https://developer.android.com/develop/ui/compose/layouts/adaptive/list-detail), offline behavior and [startup and scrolling benchmarks](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview) |
| 10 | Reproducibility | Clean build, Android and [API tests](https://ktor.io/docs/server-testing.html) in CI, data model, design decisions and recorded demo |

**Final walkthrough.** Change arrival time, explain the VND 200,000 choice and submit a request. Approve on a second device. Wait for the guest device to sync, enable airplane mode and reopen the trip with its last update time. Finish by showing the last-room concurrency test.

[password-check]: ../legacy/app/src/main/java/project/tttn/vuhoangnam_20h1120232_hotelbookingapp/data/FirebaseHelper.java#L109
[local-login]: ../legacy/app/src/main/java/project/tttn/vuhoangnam_20h1120232_hotelbookingapp/authen/LoginActivity.java#L164
[client-price]: ../legacy/app/src/main/java/project/tttn/vuhoangnam_20h1120232_hotelbookingapp/customer/CreateBookingActivity.java#L98
[new-booking]: ../legacy/app/src/main/java/project/tttn/vuhoangnam_20h1120232_hotelbookingapp/data/FirebaseHelper.java#L608
[booking-map]: ../legacy/app/src/main/java/project/tttn/vuhoangnam_20h1120232_hotelbookingapp/data/FirebaseHelper.java#L744
[lookup]: ../legacy/app/src/main/java/project/tttn/vuhoangnam_20h1120232_hotelbookingapp/fragments/BookingOnactiFragment.java#L144
[group]: ../legacy/app/src/main/java/project/tttn/vuhoangnam_20h1120232_hotelbookingapp/fragments/SearchFragment.java#L102
[tomorrow]: ../legacy/app/src/main/java/project/tttn/vuhoangnam_20h1120232_hotelbookingapp/customer/CreateBookingActivity.java#L201
[success]: ../legacy/app/src/main/java/project/tttn/vuhoangnam_20h1120232_hotelbookingapp/customer/CreateBookingActivity.java#L176
[pending]: ../legacy/app/src/main/java/project/tttn/vuhoangnam_20h1120232_hotelbookingapp/data/FirebaseHelper.java#L616
[expiry]: ../legacy/app/src/main/java/project/tttn/vuhoangnam_20h1120232_hotelbookingapp/data/FirebaseHelper.java#L1040
[helper]: ../legacy/app/src/main/java/project/tttn/vuhoangnam_20h1120232_hotelbookingapp/data/FirebaseHelper.java
[addition]: ../legacy/app/src/test/java/project/tttn/vuhoangnam_20h1120232_hotelbookingapp/ExampleUnitTest.java#L15
[package]: ../legacy/app/src/androidTest/java/project/tttn/vuhoangnam_20h1120232_hotelbookingapp/ExampleInstrumentedTest.java#L24
