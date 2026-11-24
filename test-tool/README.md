# Trellis Session Tester

The provider test tool: an Android app that stands in for the Trellis school app on a provider's own device. It launches a learning app's content session the way the school app does, and shows what comes back: every value, and every problem in plain words.

Providers get it as `content-session-test-tool-<version>.apk` from the repository's GitHub releases. The root [README](../README.md) explains how to use it for testing an integration.

## Screens

1. **Home** lists every installed app with an activity for `com.eidu.integration.LAUNCH_CONTENT_SESSION`, with its manifest findings. With none installed, it shows the intent filter an app needs.
2. **App** holds the launch settings for one app:
   - **Test learner:** pick, add, rename or delete one.
   - **Simulated device:** pick one, and sync it.
   - **Grade:** none, `PP1`, `PP2` or `Grade1` to `Grade12`.
   - **Remaining time** and **inactivity timeout:** a preset or a custom number of seconds.
   - **Progress records:** the device's records that a launch sends, oldest first, each with its size. You can add, edit and delete them.
3. **Result** shows the last launch:
   - **Findings** come first, then the checks that passed.
   - **Values:** the outcome, the times (foreground, remaining time sent, launch to result), `additionalData`, `errorDetails` and the progress record, each with its size against its limit.
   - **Buttons:** Launch again, Share as JSON, and Copy on each value.
4. **History** lists the last 100 launches, newest first.
5. **Help** has one entry per check: what it means, why it matters in a school, how to fix it, and a wrong and a right example. It also lists the rules to check by hand.

## Findings

| Level | Meaning |
| --- | --- |
| Error | The school app can't launch the app, or would change or drop part of the result. |
| Warning | The school app keeps the result as received, but the app breaks a rule of the spec. |
| Near limit | Within the limits, but close: a progress record over 1 KB, or `additionalData` over 24 KB. |

## Where the checks live

- **Result rules:** come from the library's `ContentSessionResultReader`, the same code the school app uses. Each reader problem becomes a finding at the same level: a reader Error is an Error, and a reader Warning is a Warning.
- **The test tool's own checks** are in `check/`, as plain Java that's tested on the JVM:
  - `ManifestChecks` checks the manifest entry.
  - `ResultChecks` checks the time against the launch request and flags values that are close to a limit.
- **Help text:** `HelpEntries`.

## Simulated devices

Each test learner has progress records on Device A, Device B and a simulated school server, as in `model/SimulatedSchool`.

- **At launch,** the selected device sends its 50 most recent records for that learner and app, oldest first.
- **A returned record** is stored on that device and marked as not synced.
- **Sync** sends a device's unsynced records to the server, then takes every server record the device doesn't have yet. A record written on Device A reaches Device B only after A syncs and then B syncs.

Everything is stored in one JSON file in the app's private storage (`store/`). A launch that's waiting for its result is stored too, so a result still arrives if Android stops the test tool while the learning app is in front.

## Tests

- **JVM tests** (`src/test`) cover the manifest, time and near-limit checks, the record selection and sync, and the JSON round trip.
- **Instrumented tests** (`src/androidTest`) launch a fake session app that returns each broken result through a real activity result, and check that the right finding appears.
  - The fake app lives in the debug source set (`src/debug`), because `ActivityScenario` needs it in the app's own process.
  - It isn't exported, and Home leaves the test tool's own package out.
