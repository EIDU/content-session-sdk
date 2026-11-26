# Building and releasing

This file is for Trellis developers maintaining the SDK. The [README](README.md) is for provider developers.

## Repository layout

| Folder | What it holds |
| --- | --- |
| `library/` | The session launch library that providers, the school app, the test tool and the demo app use. |
| `test-tool/` | The provider test tool, Trellis Session Tester: an app that launches a learning app's content session like the school app does and explains what comes back. |
| `demo-app/` | Our demo session app, "Count with Twiga": a sample learning app that providers read, and that we test the test tool against. |
| `signing/` | The debug keystore every APK is signed with (see [Signing](#signing)). |

## Building and testing

You need JDK 21 and the Android SDK (with `sdk.dir` in `local.properties`, or `ANDROID_HOME` set).

```sh
./gradlew check              # lint, formatting and JVM tests, for the library and both apps
./gradlew connectedCheck     # instrumented tests; needs a device or emulator
./gradlew spotlessApply      # formats the Java code (Google Java Format, AOSP style)
./gradlew :test-tool:installDebug :demo-app:installDebug   # puts both apps on a device
```

CI runs `check` and the instrumented tests on API 21 and 34 for every pull request and every push to `main`. It also builds both apps' release APKs and keeps them as the run's `apks` artifact, so a pull request can be tried on a device.

Both apps use the library from source (`project(":library")`), so they always match it.

Tests that need a real `Intent`, `Bundle` or `Parcel` are instrumented tests in `library/src/androidTest`, because those classes are stubs on the JVM.

## Signing

Every build of both apps, local, CI or release, is signed with `signing/debug.keystore` (password `android`, alias `androiddebugkey`). Android only installs an update over an app signed with the same key, and CI would otherwise make a new debug key on every run, so providers would have to uninstall before each update.

The key isn't a secret: it only proves that two APKs come from this repo, and the apps are test tools. Don't use it for anything else, and don't replace it, or providers can't update the apps they have.

## Rules that keep the contract stable

- **The wire format is the contract.** Intent extra names, their types and the outcome names are what apps without the library rely on. Don't rename or retype them; tests in `RunContentSessionRequestIntentTest` and `RunContentSessionResultIntentTest` pin them.
- **Additive changes** keep the action and raise the contract `VERSION` in `RunContentSessionRequest` or `RunContentSessionResult`: new optional extras, new learning scope keys, new outcomes.
- **Breaking changes** get a new intent action. Hosts keep supporting the old one while apps use it.
- **Limits** live in `ContentSessionLimits`. Change them together with the spec page and the README.
- **The spec page** (published on Notion, linked from the README) and the README must describe the same rules as the code.

## Releasing a version

A release is a GitHub release in this repository with the library file attached. Providers download the `.aar` from there.

The same release also publishes the library to this repository's GitHub Packages as `com.eidu:content-session-sdk:<version>` for the school app, which takes it from there like its other internal libraries. The package has the release `.aar`, its sources jar, a POM and Gradle module metadata, which list the library's dependency on `androidx.annotation`, so Gradle adds it for the app. Providers keep using the `.aar` from the release.

1. In `CHANGELOG.md`, turn the `## [Unreleased]` section into the new version's, headed `## [x.y.z] - YYYY-MM-DD` with the release date, and merge it to `main`. Use the same date in the spec page's "Changes" section.
2. Wait for CI to pass on that commit on `main`, then tag it and push the tag:

   ```sh
   git tag 0.1.0
   git push origin 0.1.0
   ```

3. The `Release` workflow stops if the tagged commit isn't on `main`, if CI (including the instrumented tests) hasn't passed on it, or if `CHANGELOG.md` has no dated section for the version. Otherwise it runs `check`, builds the release files, publishes the library to GitHub Packages as `com.eidu:content-session-sdk:x.y.z`, and creates the GitHub release with the changelog section as its notes. Versions starting with `0.` are marked as pre-releases. The release files are:
   - `content-session-sdk-x.y.z.aar` and `content-session-sdk-x.y.z-sources.jar`
   - `content-session-test-tool-x.y.z.apk` and `content-session-demo-app-x.y.z.apk`, with `versionName` x.y.z and `versionCode` x·10000 + y·100 + z

   The version comes from the tag (`-PsdkVersion=x.y.z`) for the GitHub release and the package alike. GitHub Packages doesn't take the same version twice: if the workflow fails after publishing, re-running it fails too, so create the GitHub release by hand (`gh release create`, with the files from `./gradlew :library:releaseFiles :test-tool:releaseFiles :demo-app:releaseFiles -PsdkVersion=x.y.z`), or delete the package version first.
4. Tell the providers in their Slack channels, and update the version in the spec page if it names one.

To build the release files locally: `./gradlew :library:releaseFiles :test-tool:releaseFiles :demo-app:releaseFiles -PsdkVersion=x.y.z`. They end up in each module's `build/release/`.

To check what the package would contain without publishing it, publish it to a folder: `./gradlew :library:publishToMavenLocal -PsdkVersion=x.y.z -Dmaven.repo.local=$PWD/build/m2`. Without `-Dmaven.repo.local` it goes to `~/.m2`, where an app with `mavenLocal()` in its repositories would pick it up. Only the `Release` workflow publishes to GitHub Packages; the build refuses to publish there without `-PsdkVersion`.
