# Building and releasing

This file is for Trellis developers maintaining the SDK. The [README](README.md) is for provider developers.

## Repository layout

| Folder | What it holds |
| --- | --- |
| `library/` | The session launch library that providers, the school app, the test tool and the demo app use. |
| `test-tool/` | The provider test tool (not built yet). |
| `demo-app/` | Our demo session app (not built yet). |

## Building and testing

You need JDK 21 and the Android SDK (with `sdk.dir` in `local.properties`, or `ANDROID_HOME` set).

```sh
./gradlew check              # lint, formatting and JVM tests
./gradlew connectedCheck     # instrumented tests; needs a device or emulator
./gradlew spotlessApply      # formats the Java code (Google Java Format, AOSP style)
```

CI runs `check` and the instrumented tests on API 21 and 34 for every pull request and every push to `main`.

Tests that need a real `Intent`, `Bundle` or `Parcel` are instrumented tests in `library/src/androidTest`, because those classes are stubs on the JVM.

## Rules that keep the contract stable

- **The wire format is the contract.** Intent extra names, their types and the outcome names are what apps without the library rely on. Don't rename or retype them; tests in `RunContentSessionRequestIntentTest` and `RunContentSessionResultIntentTest` pin them.
- **Additive changes** keep the action and raise the contract `VERSION` in `RunContentSessionRequest` or `RunContentSessionResult`: new optional extras, new learning scope keys, new outcomes.
- **Breaking changes** get a new intent action. Hosts keep supporting the old one while apps use it.
- **Limits** live in `ContentSessionLimits`. Change them together with the spec page and the README.
- **The spec page** (published on Notion, linked from the README) and the README must describe the same rules as the code.

## Releasing a version

The library isn't published to Maven Central or any other package registry. A release is a GitHub release in this repository with the library file attached.

1. Add a section for the new version to `CHANGELOG.md`, headed `## [x.y.z] - YYYY-MM-DD` with the release date, and merge it to `main`. Use the same date in the spec page's "Changes" section.
2. Wait for CI to pass on that commit on `main`, then tag it and push the tag:

   ```sh
   git tag 0.1.0
   git push origin 0.1.0
   ```

3. The `Release` workflow stops if the tagged commit isn't on `main`, if CI (including the instrumented tests) hasn't passed on it, or if `CHANGELOG.md` has no dated section for the version. Otherwise it runs `check`, builds `content-session-sdk-x.y.z.aar` and `content-session-sdk-x.y.z-sources.jar`, and creates the GitHub release with the changelog section as its notes. Versions starting with `0.` are marked as pre-releases.
4. Tell the providers in their Slack channels, and update the version in the spec page if it names one.

To build the release files locally: `./gradlew :library:releaseFiles -PsdkVersion=x.y.z`. They end up in `library/build/release/`.
