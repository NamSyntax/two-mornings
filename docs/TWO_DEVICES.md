# A booking across two Android emulators

The [demo runner](../scripts/two-device-demo.py) sends a request from one Android app, approves it from another and checks that the traveler can still read the receipt after losing the connection and restarting the app. Both clients use the same local Ktor service and PostgreSQL database.

## Run the journey

Use two unlocked Android virtual devices with the debug APK installed, English labels, portrait orientation and network time. Start in **Practice** or **Local API**. Use an idle demo database with Pine Veranda available for the next Friday and Saturday. Keep both devices free of other input during the run.

1. Follow the [server prerequisites](../server/README.md#run-a-two-device-demo). In one terminal at the repository root, start `./server/run-demo.sh` and leave it running. Stopping the server discards its temporary database.
2. In a second terminal, use Python 3 and Android platform tools. No Python packages are required. Replace the example serials with the two emulators you started.

   ```sh
   adb devices
   ./scripts/two-device-demo.py --guest emulator-5588 --host emulator-5586
   ```

The runner selects **Traveler** and **Pine & Market host** under **Account → Local API**. It restarts the app without clearing data, leaves the demo profiles selected and restores the original ADB reverse mappings for port 8080. It refuses physical devices and conflicting mappings.

## What a passing run verifies

Every booking change happens through the app. The runner uses UI Automator to locate labels, then follows the new request ID through both receipts. Read-only calls to `/v1/trips` and `/v1/calendar` independently check the server state.

| Step | Android evidence | Rooms available Friday / Saturday |
| --- | --- | --- |
| Send | The traveler and host see the same pending ID | 1 / 1 |
| Approve | Both receipts show **Confirmed** | 0 / 0 |
| Disconnect | With only the guest's ADB reverse removed, a fresh app process shows the cached ID, offline warning and disabled **Cancel booking** action | |
| Reconnect and cancel | Both receipts show **Cancelled** for that ID | 1 / 1 |

One local run completed in 87 seconds with request `b6a21871-7244-49f5-9517-6be39ce46601`. The runner prints a new ID on each successful submission. The offline step isolates the app from the local API while leaving device network settings unchanged.

If interrupted after submission, use the printed ID in **Trips** to withdraw or cancel the request before retrying. Restore the connection with `adb -s GUEST_SERIAL reverse tcp:8080 tcp:8080` if necessary. The script never approves a request that existed before the run.
