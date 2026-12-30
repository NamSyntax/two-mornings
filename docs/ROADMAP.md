# Two Mornings

*Wake up somewhere new.*

Two Mornings helps travelers choose small hotels and homestays in Vietnam. It starts with a question familiar to overnight bus passengers. **If I arrive at 6 a.m., what can I do with my bags before check-in?**

## What shipped

The [first Android demo](https://github.com/NamSyntax/two-mornings/tree/v0.1.0) explored a fixed weekend. The course edition extends it through a host decision, a confirmed stay and a review. You can rehearse the entire journey offline or connect two Android clients to the [booking service](../server/README.md).

| Stage | Delivered | How to inspect it |
| --- | --- | --- |
| 1 · Discovery | Hotel and homestay catalog, arrival times, shortlist and prices | [First release](https://github.com/NamSyntax/two-mornings/releases/tag/v0.1.0) |
| 2 · Trip planning | Date picker and weekend shortcut, rooms, party limits, total budget and two-stay comparison | [Discovery tests](../app/src/androidTest/kotlin/dev/namsyntax/twomornings/GuestDiscoveryTest.kt) |
| 3 · Reservations | Profiles, optional Firebase identity, quotes, server authorization, approval and cancellation | [API tests](../server/src/test/kotlin/dev/namsyntax/twomornings/server/ApiIntegrationTest.kt) and [database tests](../server/src/test/kotlin/dev/namsyntax/twomornings/server/BookingIntegrationTest.kt) |
| 4 · Hosting | Host inbox, daily rates, closures, arrival policies, offline receipts and reviews | [Practice journeys](../app/src/androidTest/kotlin/dev/namsyntax/twomornings/PracticeJourneyTest.kt) and [two devices](TWO_DEVICES.md) |
| 5 · Evaluation | Automated checks, performance measurements, accessible labels and a recorded demonstration | [Measurements](PERFORMANCE.md), [walkthrough](WALKTHROUGH.md) and [verification workflow](../.github/workflows/android.yml) |

The catalog uses simulated properties and payment at the property. Live partner operations, online payments, chat and itinerary planning are outside the course scope. No field interviews or usability studies have been conducted. The [study guide](RESEARCH.md) defines the next evaluation with real travelers and hosts.

## The reference weekend

Two guests have a budget of VND 2 million for a weekend in Da Lat. They want a private room with a view. The [demo catalog](../app/src/main/kotlin/dev/namsyntax/twomornings/data/DemoStayRepository.kt) offers three fictional stays. Two illustrate why the cheapest room might cost the guests part of their morning.

| Two nights for two guests | Pine Veranda | Market House |
| --- | --- | --- |
| Room | Homestay with a private balcony facing the pines | Hotel with a city view and a lift |
| Luggage storage | From 6 a.m. | From 8 a.m. |
| Check-in | 2 p.m. | 1 p.m. |
| What to consider | A 150 m uphill walk with luggage | Early traffic near the market |
| Total in VND, including tax | 780,000 + 820,000 + 80,000 fee = **1,680,000** | 720,000 + 760,000 = **1,480,000** |

Market House saves the pair VND 200,000. Pine Veranda gives them two extra hours to explore without their bags. Change the arrival hour to see how the choice changes.

## What to validate

These questions guide fieldwork on the trade-offs travelers make before check-in.

- **Trip length and budget.** Test a whole-trip budget and flexible dates with families.
- **Weekends.** Test a weekend shortcut alongside a full calendar.
- **Arrival policies.** [Dalat Palace](https://www.dalatpalacehotel.com/thong-tin-chung/) lists 2 p.m. check-in. [Terracotta Da Lat](https://dalat.terracottaresort.com/tin-tuc/chinh-sach-nhan-tra-phong-72.html) describes a possible 50% surcharge for early check-in between 6 a.m. and noon, subject to availability. Show luggage storage, room access and fees separately for each property.

Borrow familiar destination, date and guest controls from [Booking.com](https://www.booking.com/country/vn.html). [Airbnb’s upfront totals](https://news.airbnb.com/total-price-display-is-now-standard-globally) include fees before tax. Show the full amount including tax wherever available and identify any unknown charges. Adapt [Plum Guide’s Home Truths](https://www.plumguide.com/journal/plum-guide-vs-airbnb) into one practical caveat per listing. [Go2Joy](https://go2joy.vn/vi-vn) offers hourly and overnight stays. Two Mornings prices by night and uses arrival time to help guests plan.

The name evokes a weekend away. Before a public launch, test whether people can find it after hearing it once and whether they assume a two-night limit. Pair the name with “Hotels & homestays” in store listings. Trademark, domain and account availability remain unverified.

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

## Engineering decisions

[View the architecture](architecture.svg) · [Edit in Excalidraw](architecture.excalidraw) · [Choose a connection](OPERATIONS.md)

**Keep the catalog small.** Android bundles three fictional listings and their photos. The active calendar supplies the price, remaining inventory and arrival hours for the selected dates. Hosts can change rates or block a night without changing a listing. The current [property model](../shared/src/main/kotlin/dev/namsyntax/twomornings/booking/Pricing.kt) supports one unit type per property.

**Keep trip details available on the road.** Compose observes two state flows. Explore restores the search plan from Android saved state. The reservation view model serializes account changes and refreshes. Room stores the shortlist and the last synchronized receipts by connection and identity. A lost connection leaves the cached receipt readable and prevents booking actions. The Practice ledger runs entirely on the device and never syncs to an API.

**Give the server the final decision.** The Android client shares price calculations and JSON types with Ktor. The API independently verifies identity, ownership, rates, deadlines and inventory using PostgreSQL. A separate Gradle build lets server tests run without an Android SDK. See the [schema](../server/src/main/resources/schema.sql) and [booking rules](../server/README.md#booking-rules).

| Event | Booking guarantee |
| --- | --- |
| Quote | Use property-local dates and integer VND for each night. Check-out uses no inventory. A change in rate or arrival policy before submission requires a new quote and consent. |
| Request | A caller and retry key identify one request. A pending request keeps the price until its deadline and consumes no inventory. |
| Approval | Lock the request, then lock inventory rows in ascending date order. Allocate all nights in the same transaction. Competing approvals for the last room yield one confirmation. |
| Withdrawal, rejection or expiry | Close the pending request. A server task advances deadlines even while Android is closed. |
| Cancellation | Before the cutoff, return the rooms once. Preserve any separate host closure. |
| Checkout | Complete the trip at local noon. Allow one review from its guest, including whether luggage storage matched the listing. |

## Evaluation still requiring people

The field study targets five travelers and two hosts. Ask guests to explain their choice, the full amount owed and whether a pending request guarantees a room. Observe owners maintaining exceptions on the calendar. The desired outcome is four of five travelers completing a request unaided and understanding its status. Record actual outcomes only after the sessions.

The [operations guide](OPERATIONS.md) separates practice and local checks from deployment checks that need a Firebase project. TalkBack testing on a supported device and performance measurements on physical hardware remain separate from emulator checks.

## Proposed 100-point review

| Points | Area | Evidence |
| ---: | --- | --- |
| 30 | Booking correctness | Last-room contention, price changes, retries, date boundaries and cancellation tests |
| 20 | Product experience | Observed comparisons of time, access and price, with accurate understanding of booking status |
| 15 | Privacy and security | No stored raw passwords, denied cross-account reads and denied edits to another host’s property |
| 15 | Android architecture | Interchangeable repositories, restored state after process death and independent business logic tests |
| 10 | Interface quality | TalkBack, large text, light and dark themes, [large screens](https://developer.android.com/develop/ui/compose/layouts/adaptive/list-detail), offline behavior and [startup and scrolling benchmarks](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview) |
| 10 | Reproducibility | Clean build, Android and [API tests](https://ktor.io/docs/server-testing.html) in CI, data model, design decisions and recorded demo |

Use the [three-minute walkthrough](WALKTHROUGH.md) to present the project. The rubric describes what to assess. It does not award a score.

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
