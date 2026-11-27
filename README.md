# Content Session SDK

This SDK lets the Trellis school app open your learning app for one learner's **content session**. A content session lasts up to 30 minutes, and in it your app chooses what the learner does. When the session ends, your app hands back a short result and, optionally, a **progress record**: a short string about the learner that the school app gives back to your app the next time it opens for that learner, on any device in the school.

The full spec, with the reasoning behind it, is on the published Notion page: [Session launch for learning apps](https://season-tourmaline-c50.notion.site/Session-launch-for-learning-apps-overview-for-providers-draft-41e972ac4b9781068398fdef29c06161). This README repeats what you need to integrate.

> The SDK is at version 0.x while we test it with the first apps. Names and rules may still change; every change is listed in [CHANGELOG.md](CHANGELOG.md).

## Contents

1. [How a content session works](#how-a-content-session-works)
2. [Getting the library](#getting-the-library)
3. [Declaring the session activity](#declaring-the-session-activity)
4. [Reading the launch](#reading-the-launch)
5. [Ending the session](#ending-the-session)
6. [Time](#time)
7. [Progress records](#progress-records)
8. [additionalData](#additionaldata)
9. [Limits](#limits)
10. [Without the library](#without-the-library)
11. [Rules for your app](#rules-for-your-app)
12. [Testing your integration](#testing-your-integration)
13. [Versions and compatibility](#versions-and-compatibility)
14. [Getting help](#getting-help)

## How a content session works

1. **Launch.** A teacher picks a learner in the school app. The school app starts your session activity with the time left in the session, the learner's grade, and the learner's progress records for your app.
2. **Play.** Your app chooses the content and uses the progress records to continue where the learner left off.
3. **End.** When the time is up, the learner is inactive, the learner exits, your app has nothing more to offer, or an error occurs, your app returns a result and finishes. The learner is back in the school app.
4. **Record.** The school app stores the result and the new progress record, and syncs them when it has a connection.

This is separate from the existing unit launch (`com.eidu.integration.LAUNCH_LEARNING_UNIT` in `com.eidu:integration-library`). Your app doesn't need a learning package or a content provider, and it isn't told who the learner is.

## Getting the library

1. **Get access.** This repository is private. Ask Trellis (see [Getting help](#getting-help)) for a GitHub invite for each developer who needs it.
2. **Download** `content-session-sdk-<version>.aar` from the [latest release](../../releases). The release also has `content-session-sdk-<version>-sources.jar`, which lets Android Studio show the documentation.
3. **Add it to your app.** Put the `.aar` in your app module's `libs` folder and add it to the module's build file.

   Kotlin (`build.gradle.kts`):

   ```kotlin
   dependencies {
       implementation(files("libs/content-session-sdk-0.2.0.aar"))
       // A library added as a file doesn't bring its own dependencies. Most AndroidX apps
       // already have this one; add it if yours doesn't.
       implementation("androidx.annotation:annotation:1.9.1")
   }
   ```

   Groovy (`build.gradle`):

   ```groovy
   dependencies {
       implementation files('libs/content-session-sdk-0.2.0.aar')
       implementation 'androidx.annotation:annotation:1.9.1'
   }
   ```

4. **Check the requirements.** Minimum Android SDK 21. The library is written in Java and works the same from Kotlin.

The classes are in the package `com.eidu.integration`, next to the existing integration library's classes, and the two libraries can be used in the same app. You only need the classes listed below; the package `com.eidu.integration.host` is for the school app and the test tool.

## Declaring the session activity

Declare exactly one activity that handles the session launch:

```xml
<activity
    android:name=".SessionActivity"
    android:exported="true">
    <intent-filter>
        <action android:name="com.eidu.integration.LAUNCH_CONTENT_SESSION" />
        <category android:name="android.intent.category.DEFAULT" />
    </intent-filter>
</activity>
```

- **Exactly one.** The school app finds your session activity by this intent filter, without any registration on our side. If it finds none, or more than one, it can't launch your app.
- **Exported.** `android:exported="true"` lets the school app start the activity.
- **Default launch mode.** Keep the standard launch mode and don't set a `taskAffinity`, so the result reaches the school app and the learner returns to it.

## Reading the launch

Read the launch in your session activity's `onCreate`:

```kotlin
class SessionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val request = try {
            RunContentSessionRequest.fromIntent(intent)
        } catch (e: IllegalArgumentException) {
            // The launch is broken; tell the school app instead of crashing.
            finishWith(RunContentSessionResult.of(ContentSessionOutcome.Error, 0).withErrorDetails(e.toString()))
            return
        }
        if (request == null) {
            finish() // Not a content session launch.
            return
        }

        val grade = request.learningScopes.grade // for example "Grade2", or null
        val records = request.progressRecords    // oldest first, may be empty
        startSession(request.remainingForegroundTimeInMs, request.inactivityTimeoutInMs, grade, records)
    }
}
```

```java
public class SessionActivity extends ComponentActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        RunContentSessionRequest request;
        try {
            request = RunContentSessionRequest.fromIntent(getIntent());
        } catch (IllegalArgumentException e) {
            // The launch is broken; tell the school app instead of crashing.
            finishWith(RunContentSessionResult.of(ContentSessionOutcome.Error, 0)
                    .withErrorDetails(e.toString()));
            return;
        }
        if (request == null) {
            finish(); // Not a content session launch.
            return;
        }

        String grade = request.learningScopes.grade;    // for example "Grade2", or null
        List<String> records = request.progressRecords; // oldest first, may be empty
        startSession(request.remainingForegroundTimeInMs, request.inactivityTimeoutInMs, grade, records);
    }
}
```

`fromIntent` returns null if the intent isn't a content session launch, and throws `IllegalArgumentException` if a required value is missing or has the wrong type.

| Value | Type | Meaning | Example |
| --- | --- | --- | --- |
| `version` | `int` | Version of the launch contract. | `1` |
| `contentSessionId` | `String` | A new ID for each launch. Use it to label anything your app reports about this session. | `"4f6a1c2e-7b1d-4c55-9d1f-0a8e2b3c4d5e"` |
| `remainingForegroundTimeInMs` | `long` | Foreground time the learner has left. End with `TimeUp` when it's used. | `1800000` (30 minutes) |
| `inactivityTimeoutInMs` | `long` | End with `TimeoutInactivity` after this much foreground time without a touch. | `120000` (2 minutes) |
| `learningScopes.grade` | `String` or null | The grade of the learner's class: `PP1`, `PP2`, `Grade1` … `Grade12`. Always a single grade. | `"Grade2"` |
| `progressRecords` | `List<String>` | The learner's most recent progress records for your app, oldest first, at most 50. Empty for a new learner. | `["{\"v\":1,\"readBooks\":\"0101\"}"]` |

## Ending the session

When the session ends, build a result, set it and finish:

```kotlin
private fun finishWith(result: RunContentSessionResult) {
    setResult(Activity.RESULT_OK, result.toIntent())
    finish()
}

// For example, when time is up:
finishWith(
    RunContentSessionResult.of(ContentSessionOutcome.TimeUp, foregroundDurationInMs)
        .withAdditionalData(activitiesJson)
        .withProgressRecord(progressRecordJson)
)
```

```java
private void finishWith(RunContentSessionResult result) {
    setResult(Activity.RESULT_OK, result.toIntent());
    finish();
}

// For example, when time is up:
finishWith(
        RunContentSessionResult.of(ContentSessionOutcome.TimeUp, foregroundDurationInMs)
                .withAdditionalData(activitiesJson)
                .withProgressRecord(progressRecordJson));
```

Always finish with `RESULT_OK` and a result, also when something went wrong: the school app records a crash or a missing result as an error.

| Outcome | Use when |
| --- | --- |
| `TimeUp` | `remainingForegroundTimeInMs` of foreground time has been used. |
| `TimeoutInactivity` | `inactivityTimeoutInMs` of foreground time has passed without any touch. |
| `Abort` | The learner left early, through your exit control or the system back button. |
| `ContentComplete` | Optional: your app has nothing more to offer this learner right now. |
| `Error` | A technical problem stopped the learner from starting or continuing. Add `withErrorDetails(...)`, for example a stack trace. |

| Result value | Required | Meaning |
| --- | --- | --- |
| `contentSessionOutcome` | Yes | How the session ended, from the table above. |
| `foregroundDurationInMs` | Yes | Time the learner spent in your app in the foreground. Leave out time in the background and, where possible, loading time. |
| `additionalData` | No | A JSON object describing what the learner did. See [additionalData](#additionaldata). |
| `errorDetails` | With `Error` | Diagnostic information. Shortened to 32 KB if longer. |
| `progressRecord` | No | The learner's new progress record. At most one per session. See [Progress records](#progress-records). |

## Time

- **Count foreground time only.** The session counts the time your activity is resumed and visible. Time in the background, and time in the school app before the launch, doesn't count.
- **End on time.** When the learner has used `remainingForegroundTimeInMs` of foreground time, end with `TimeUp`. The value is normally 30 minutes, but the school app can pass any value, so always use it rather than a fixed length.
- **End on inactivity.** After `inactivityTimeoutInMs` of foreground time without a touch, end with `TimeoutInactivity`.
- **Exit and back.** Your exit control (top left) and the system back button end the session with `Abort`.
- **What we record.** The school app records both your `foregroundDurationInMs` and the time from launch to result, so loading time and time outside your app are visible to us.

A simple way to count foreground time and inactivity:

```kotlin
private var foregroundMs = 0L
private var resumedAt = 0L
private var lastTouchAt = 0L

override fun onResume() {
    super.onResume()
    resumedAt = SystemClock.elapsedRealtime()
    lastTouchAt = resumedAt
}

override fun onPause() {
    super.onPause()
    foregroundMs += SystemClock.elapsedRealtime() - resumedAt
}

override fun dispatchTouchEvent(event: MotionEvent): Boolean {
    lastTouchAt = SystemClock.elapsedRealtime()
    return super.dispatchTouchEvent(event)
}

// Check both regularly while resumed, for example every second:
// foregroundMs + (now - resumedAt) >= remainingForegroundTimeInMs  -> TimeUp
// now - lastTouchAt >= inactivityTimeoutInMs                       -> TimeoutInactivity
```

## Progress records

KET classrooms have several devices, and a learner won't always use the same one. Your app can't rely on storing learner progress on the device. Instead, at the end of each session it returns a progress record, and the school app gives the learner's records back at the next launch, on any device in the same school.

**What goes in, and what doesn't**

- **In:** only what your app needs to carry on with this learner next time. For example, which books they've read, their level in each skill, or where to resume.
- **Out:** analytics. Time per activity, answers, scores and re-reads belong in `additionalData`. That is never passed back to your app; progress records are passed back at every launch, so they need to stay small.
- **Shape:** up to you. It's a string; we recommend a small JSON object with a version number, so you can change the format later.

**How records reach your app**

- Each session adds at most one record. Records are never edited or deleted.
- At launch you get the learner's 50 most recent records, oldest first. Don't rely on having the learner's full history.
- Records written on one device reach other devices only after both have synced, which can take days when a school is offline. Your app must work with missing or late records, and with no records at all for a new learner.
- Device clocks can be wrong, so timestamps in records are only roughly right.

**Three ways to use them**

1. **Latest state only (simplest).** Each record holds the learner's complete state. At launch, continue from the newest record. If a learner plays on two devices before they sync, one device's progress wins.
2. **State plus events, replayed (recommended).** Each record holds the learner's complete state at the end of the session, the events of that session, and when the session ended. At launch, start from the oldest record's `state` and replay the `events` of the later records in order of `endedAt`. Progress from every device is kept, and every device reaches the same result.

   ```json
   {
     "v": 1,
     "endedAt": "2026-11-20T09:41:00Z",
     "state": { "readBooks": "00001001100001111001000111000" },
     "events": [ { "type": "bookFinished", "id": "book-17" } ]
   }
   ```

3. **A state that merges itself.** Choose a state you can combine in any order, and merge every record you receive. For example, "which books has the learner read" as a bit string, combined with a bitwise OR, or "highest level per skill", combined by taking the higher value. The [demo app](demo-app/) works this way, and shows how to offer "start over" when records can't be deleted.

**Examples**

- **A reading app.** Give each book a fixed position in a bit string: `1` for read. A library of 200 books takes 200 characters: `{ "v": 1, "readBooks": "00001001100001111001000111000" }`.
- **A learning-games app.** Keep a level per skill and the next activity as the state, and completed activities and level changes as events: `{ "v": 1, "state": { "skillLevels": { "counting": 4 }, "nextActivity": "add-within-5" }, "events": [ ... ] }`.

**Privacy.** No names, photos, device identifiers or other personal data. Records aren't encrypted.

## additionalData

`additionalData` is a JSON object describing what the learner did. Its shape is up to you. If you want the KET dashboards to show what learners did and for how long, include a list of activities:

```json
{
  "activities": [
    { "id": "book-17", "type": "book", "foregroundDurationInMs": 412000, "completed": true },
    { "id": "book-42", "type": "book", "foregroundDurationInMs": 790000, "completed": false }
  ]
}
```

Apps built around exercises or units can add a `score` and individual answers to each activity. Only JSON objects show up on dashboards. No personal data.

## Limits

Sizes are bytes of the value's UTF-8 encoding. The constants are in `ContentSessionLimits`, and `ContentSessionLimits.utf8SizeInBytes(value)` measures a value.

| What | Limit | When it's over |
| --- | --- | --- |
| One progress record | 2 KB (2,048 bytes); aim for well under 1 KB | `withProgressRecord` throws. If a result without the library is over, the school app drops the record and keeps the rest of the result. |
| Progress records at launch | The 50 most recent | Older records aren't passed. |
| `additionalData` | 32 KB (32,768 bytes) | `withAdditionalData` throws. If a result without the library is over, the school app drops it. |
| `errorDetails` | 32 KB (32,768 bytes) | `withErrorDetails` shortens it. |

The library checks limits when you build the result, so you see the error during development rather than in schools.

## Without the library

Apps built with Unity, Flutter, React Native or a web view can read and write the intent extras directly, or keep a thin native activity that uses the library and passes the values to the engine. The activity declaration above is required either way.

**Launch** (action `com.eidu.integration.LAUNCH_CONTENT_SESSION`):

| Extra | Type |
| --- | --- |
| `version` | `int` |
| `contentSessionId` | `String` |
| `remainingForegroundTimeInMs` | `long` |
| `inactivityTimeoutInMs` | `long` |
| `learningScopes` | `Bundle` of `String`s; key `grade` |
| `progressRecords` | `String[]` |

**Result** (`setResult(RESULT_OK, intent)` with these extras):

| Extra | Type |
| --- | --- |
| `version` | `int`: `1` |
| `contentSessionOutcome` | `String`: one of `TimeUp`, `TimeoutInactivity`, `Abort`, `ContentComplete`, `Error` |
| `foregroundDurationInMs` | `long` |
| `additionalData` | `String`, optional |
| `errorDetails` | `String`, optional |
| `progressRecord` | `String`, optional |

Mind the types: `foregroundDurationInMs` must be a `long`, not an `int`, and `progressRecords` arrives as a `String[]`, not a list.

## Rules for your app

These apply in the Kenya EdTech Testbed (KET):

- No sign-in, account creation or learner selection inside the app.
- Works fully offline, with no network access at all.
- No permission prompts and no notifications.
- One exit control, top left, which ends the session with `Abort`. The system back button does the same.
- After returning the result, the app finishes and the learner is back in the school app.
- No learner data stored on the device; progress goes into progress records.

On every build, Trellis checks on a KET device that your app:

1. Opens for the right learner and grade, and continues from the learner's progress records.
2. Works with no internet connection.
3. Shows no sign-in, permission prompts or notifications.
4. Ends with the right outcome on time up, inactivity and exit, and returns cleanly to the school app.
5. Returns results and progress records that sync and come back at the next launch on another device.

## Testing your integration

Each [release](../../releases) has two apps for testing, next to the `.aar`:

- **Trellis Session Tester**, the provider test tool, `content-session-test-tool-<version>.apk`. It launches your app the way the school app does, and tells you what's wrong with what comes back.
- **The demo app**, `content-session-demo-app-<version>.apk`: "Count with Twiga", a small counting game that does everything this README describes. Its source is in [`demo-app/`](demo-app/), as a working sample.

Install them with `adb install -r <file>.apk`, or open the file on the device. A newer version installs over an older one and keeps its data.

**Using the test tool**

1. Install your app and the test tool on the same device. The test tool lists every installed app that declares the session launch, with any problem in its manifest entry.
2. Pick your app, a test learner, a grade, the remaining time and the inactivity timeout. Short times, such as 1 minute and 30 seconds, make `TimeUp` and `TimeoutInactivity` quick to try.
3. Tap **Launch**. Your app opens as it would from the school app.
4. When your app returns, the test tool shows every value it got back, with the size of each against its limit, and its findings:
   - **Error:** the school app can't launch your app, or would change or drop part of the result.
   - **Warning:** the school app keeps the result as received, but it breaks a rule or will cause trouble.
   - **Near limit:** within the limits, but close.

   Tap a finding to see what it means and how to fix it.
5. The progress record your app returned is sent at the next launch for the same test learner, as the school app does.

**Several devices.** Each test learner has records on two simulated devices and a simulated school server. A record written on Device A reaches Device B only after A and then B have synced, with each device's Sync button. Use this to check that your app copes with missing, late and merged records.

**What the test tool can't check.** Working offline, no sign-in, the exit control, the back button and ending on inactivity. Try these by hand; the test tool's help screen has the list, the same as [Rules for your app](#rules-for-your-app).

**From your own tests.** You can also launch your session activity yourself, for example from an instrumented test:

```kotlin
val request = RunContentSessionRequest.of(
    UUID.randomUUID().toString(),
    /* remainingForegroundTimeInMs = */ 5 * 60_000L,
    /* inactivityTimeoutInMs = */ 30_000L,
    LearningScopes.of("Grade2"),
    listOf("""{"v":1,"readBooks":"0101"}"""),
)
launcher.launch(request.toIntent("com.example.yourapp", "com.example.yourapp.SessionActivity"))

// In the ActivityResultCallback:
val result = RunContentSessionResult.fromIntent(activityResult.data!!)
```

`RunContentSessionResult.fromIntent` is strict: it throws if your result breaks the spec.

## Versions and compatibility

- **Library version** (for example `0.1.0`): the version of this SDK. It stays below 1.0.0 while we test it with the first apps. See [CHANGELOG.md](CHANGELOG.md).
- **Contract version** (the `version` value in the launch and the result, currently `1`): changes only when the launch or the result changes.
- **Compatibility:** new values are only ever added. Your app ignores launch values and learning scopes it doesn't know, and handles a missing optional value with a sensible default. A change that would break existing apps gets a new intent action instead.

## Getting help

- **Questions and access:** in the Slack channel you share with Trellis, or by email to Logan Bentley (logan.bentley@trellis.education) and Maté Strysewske (mate.strysewske@trellis.education).
- **Who answers:** Logan until the end of December 2026, then Maté.
