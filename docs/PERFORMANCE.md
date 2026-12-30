# Measuring Two Mornings on Android

The [measurement script](../scripts/measure-android.sh) answers two questions. How long does it take to launch a fresh app process? How often do frames finish late while scrolling Explore?

## Measured baseline

One run of the **1.0.0 debug APK** on the Android 16 x86_64 emulator, API 36, portrait 1080 × 2400 at 60 Hz. Explore showed the practice catalog with the default two-night weekend.

| Metric | Observed |
| --- | --- |
| Cold launches, in order | 1,499 · 1,525 · 1,221 · 1,391 · 1,483 ms |
| Median launch | **1,483 ms** |
| Frames per swipe, in order | 55 · 55 · 54 · 59 · 55 · 60 |
| Median frame time | 12.58 ms |
| 95th percentile frame time | 27.22 ms |
| Missed recorded deadlines | **15 of 338 frames (4.44%)** |

Every sampled frame had an Android deadline. The tail of the frame-time distribution warrants a closer look on physical hardware before tuning image loading or layout. This single emulator run cannot attribute the misses to a specific cause.

## Run the same trip

Use Bash, Python 3 and Android platform tools. Put `adb` on `PATH` or set `ANDROID_HOME`. Install the build under test first. For comparable runs, use the practice catalog with three available stays, unchanged font and display settings, and the same unlocked portrait phone. A tablet may fit the whole grid without scrolling. Keep the device idle during the run.

```sh
adb devices
./scripts/measure-android.sh emulator-5586 --starts 5 --pairs 3 > measurement.json
```

Replace the example serial with one from the device list. It is required even for a single connected device. The script restarts only Two Mornings and sends swipes while its main activity has focus. Save any unfinished work first. It leaves app data, compilation caches, system settings and graphics counters intact. Redirecting output writes the JSON on the host.

## Method

1. **Launch.** Each `am start -S -W` stops the app process, launches the main activity and records Android’s `TotalTime` in milliseconds. The script rejects failed launches and non-cold results when Android provides a launch classification. It waits two seconds after each start. The report includes all launch times and their median. This measures startup with the current disk caches and includes no guarantee that every photo has decoded.
2. **Scroll.** After the final launch, the script takes a baseline from `dumpsys gfxinfo dev.namsyntax.twomornings framestats`. Each pair drags up and back down between 73% and 32% of the screen height at the horizontal midpoint. A gesture lasts 400 ms, followed by a 700 ms pause. Sampling after each swipe reduces the chance of losing older frames from the rolling buffer.
3. **Analyze.** Only newly observed, complete rows with zero flags count. Frame time is `FrameCompleted − IntendedVsync`, converted from nanoseconds to milliseconds. The report includes each swipe’s sample count, the median and the nearest-rank 95th percentile. A frame is late if completion exceeds its recorded `FrameDeadline`. The denominator is `frames_with_budget`. Frames without a usable deadline still contribute to duration statistics.
4. **Fallback.** If no frame has a usable deadline, late-frame metrics are null. On a device with a known fixed refresh rate, `--fallback-hz 60` estimates lateness against 16.67 ms. Keep estimates separate from deadline-based measurements.

## Compare runs

Record the revision, build variant, device, refresh rate, catalog state and host load alongside the JSON. Use matching conditions for both revisions and repeat the run before investigating a regression. A late app frame is a diagnostic signal. These samples do not measure every frame presented by the display. An emulator or debug build is useful for local comparisons. Validate release performance on physical hardware before setting a target.
