# Two Mornings in three minutes

**The question** · Is a VND 200,000 saving worth two hours with your suitcases?

Use the [debug APK](https://github.com/NamSyntax/two-mornings/releases/tag/v1.0.0) in Practice on a fresh installation. Keep the default two guests, one room and next Friday to Sunday. If a previous rehearsal used the same dates, cancel that booking first or pick another available weekend. No second device or internet connection is needed.

| Time | Show | What to point out |
| --- | --- | --- |
| 0:00–0:30 | Save Pine Veranda and Market House. Open the heart in the header and choose **Compare stays**. | Both totals cover two guests and the entire weekend. Market House is cheaper. A taxi reaches its lobby and there is a lift. |
| 0:30–1:00 | Open Pine Veranda and switch between **5 AM** and **6 AM**. Open **Price details**. | Bag drop opens at 6 AM. The room opens at 2 PM. The uphill walk is 150 m. Two nights plus the VND 80,000 fee come to VND 1,680,000. |
| 1:00–1:30 | Tap **Request to book** and choose **Traveler**. Check the price and cancellation deadline, give consent and tap **Send request**. | The dates survive sign-in. Read the request ID and response deadline. The price is protected while the host decides. The room is still available. |
| 1:30–2:00 | Go back. Under **Account**, switch to **Pine & Market host**. In **Host → Inbox**, match the ID and approve the request. | Confirmation reserves both nights together. Show the two dates in **Calendar**. A different night can have its own rate, closure and bag drop time. |
| 2:00–2:35 | Switch back to **Traveler**. Open **Trips**, find the same ID and cancel the confirmed stay. | The traveler can cancel before local midnight at the start of check-in day. Return to Explore to see the room available again. |
| 2:35–3:00 | Open the completed Market House example in **Trips**. Rate the stay and answer the bag drop question. | The question brings the story back to the first morning. A guest can leave one review after checkout. |

## Prove that two devices agree

Follow [the two-device script](TWO_DEVICES.md). Keep the guest on the receipt while the owner approves. After disconnecting the guest from the API, restart the app. Read out the ID, status and last refresh time. The cancellation control stays disabled until the app reconnects.

## Race the last room

Run the competing approvals test from the repository root with JDK 17. It starts its own temporary PostgreSQL process.

```sh
./gradlew -p server test --tests '*BookingIntegrationTest.competingGuestsCanOnlyClaimTheLastRoomOnce' --rerun-tasks
```

Open [the test](../server/src/test/kotlin/dev/namsyntax/twomornings/server/BookingIntegrationTest.kt) alongside [the transaction](../server/src/main/kotlin/dev/namsyntax/twomornings/server/Trips.kt). Two competing requests can both be pending. Only one approval can allocate the last room. An eligible cancellation releases it once.

## Interface review

- Increase the system font size and switch to dark mode. Check the total, the response deadline and the full cancellation action. Rotate during checkout and check that consent still refers to the same quote.
- With TalkBack enabled on a supported device, listen for the property name and save state on each heart, selected dates, room count, consent state, review stars and booking status. Check focus after closing a sheet.
- On a wide screen, compare two properties and open a receipt. Confirm that the total stays readable and every action is reachable in landscape.
- Repeat the [startup and scrolling measurements](PERFORMANCE.md) under identical conditions before comparing builds.

For a moderated session, follow the [field study guide](RESEARCH.md). Keep its prompts separate from the answers in this walkthrough.
