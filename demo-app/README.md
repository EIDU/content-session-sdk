# Demo app: Count with Twiga

A small counting game for young learners, built only with the Content Session SDK. Twiga, a cartoon giraffe, takes the child through six lessons. It's a complete, correct content session app: read it as a sample for your own integration, and launch it from the provider test tool to see what a clean result looks like.

The APK, `content-session-demo-app-<version>.apk`, is attached to each GitHub release.

## How it plays

- **Landscape.** The app runs in landscape only, either way up. The session screens are laid out once on a 960 × 540 dp stage and scaled to fit the screen (`StageLayout`), so they look the same on a phone held sideways and on a large tablet.
- **Lesson map.** Six lessons in a row. A passed lesson has a star, the current lesson bounces, and later lessons are locked. Start over, with a confirmation, goes back to the first lesson.
- **A round.** Each lesson is a round of 20 seconds of foreground time. The child counts pictures and taps one of three big answers. Five right answers before the time is up pass the lesson; otherwise Twiga says "Let's try again" and the child stays on it.
- **The lessons.** Lessons 1 to 4 count to 3, 5, 7 and 10. Lesson 5 asks which group has more, and lesson 6 adds two groups up to 10.
- **Grade.** A new learner starts at lesson 1 in `PP1` and `PP2`, and at lesson 3 from `Grade1` up.
- **Developer menu.** A long press on Twiga in the header opens it. "Simulate a problem in the next lesson" makes the next lesson fail to load, and "Show the launch" shows the values the app received.

## Where each part of the contract is

| What | Where |
| --- | --- |
| The session activity in the manifest: one activity, exported, standard launch mode | [`AndroidManifest.xml`](src/main/AndroidManifest.xml) |
| Reading the launch; a broken launch ends with `Error` | `SessionActivity.onCreate` |
| Foreground time, `TimeUp` and `TimeoutInactivity` | [`SessionClock`](src/main/java/com/eidu/contentsession/demo/SessionClock.java), driven from `SessionActivity` (`onResume`, `onPause`, `dispatchTouchEvent`, `tick`) |
| `Abort` from the exit control (top left) and the back button | `SessionActivity` (`R.id.exit`, `onBackPressed`) |
| `ContentComplete` when the last lesson is passed | `SessionActivity.endRound` |
| `Error` when lesson files can't be loaded | [`LessonAssets`](src/main/java/com/eidu/contentsession/demo/LessonAssets.java) and `SessionActivity.startRound` |
| Building and returning the result, always with `RESULT_OK` | `SessionActivity.endSession` |
| Progress records | [`Progress`](src/main/java/com/eidu/contentsession/demo/Progress.java) |
| `additionalData` | [`SessionReport`](src/main/java/com/eidu/contentsession/demo/SessionReport.java) |

`SessionClock`, `Progress`, `SessionReport`, `Round`, `Question` and `Lessons` have no Android code apart from `org.json`, so they're unit-tested in `src/test` and easy to copy.

## Progress records with a reset

Each session ends by returning the learner's current state:

```json
{"v":1,"resets":0,"lesson":3}
```

At launch, the app takes the record with the highest `resets`, and of those the highest `lesson`. Records from several devices, in any order, give the same answer.

Records can't be deleted, so Start over returns a new record with `resets` one higher and `lesson` back at the start. That record outranks every older one. The cost is that a reset on one device wins over progress made on another device before the reset reached it, which is what you'd expect from a reset button.

## additionalData

Deliberately detailed, to show what's useful: one activity per round, in the README's `activities` shape, with the outcome (`Passed`, `NotPassed` or `Interrupted`), score, right and wrong answers, foreground time, and the round's `Action` and `Evaluation` events. A long session could pass the 32 KB limit, so before returning, the app drops the events of the oldest rounds until the data is under 24 KB and sets `"eventsTruncated": true`. Every round's summary is kept.

## Assets

Everything is drawn and synthesised for this app by [`asset-sources/generate_assets.py`](asset-sources/generate_assets.py), so there are no licences to track. Run it from the repository root with Python 3 and Pillow:

```sh
python demo-app/asset-sources/generate_assets.py
```

- **Lesson content** is in `src/main/assets/lessons/`: `lessons.json`, the counting pictures (`pictures/*.webp`, 120 px, the largest they're shown on a 1080p tablet) and the sounds (`sounds/*.ogg`, Ogg Vorbis, mono 16 kHz, each under half a second). The app loads them at run time.
- **App chrome** is in `src/main/res/`: Twiga and the background (1920 × 1080, a 1080p tablet held sideways) as WebP in `drawable-nodpi`, icons as vector drawables, and the launcher icon.
- Release builds shrink code and resources.

## Tests

- `./gradlew :demo-app:test`: the clock, the round and question rules, combining records (including resets and two devices), and keeping `additionalData` under 24 KB.
- `./gradlew :demo-app:connectedCheck`: launches the session activity like the school app and checks each outcome, with every result read by the SDK's `ContentSessionResultReader` and no problems allowed.
