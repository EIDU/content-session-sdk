# Changelog

All notable changes to the Content Session SDK. Versions follow [semantic versioning](https://semver.org); while the version is 0.x, a minor version may change the API. Each heading has the release date.

## [0.2.0] - 2026-11-27

The library's code is unchanged.

- Trellis Session Tester, the provider test tool (`content-session-test-tool-<version>.apk`): launches a learning app's content session like the school app does, with test learners, simulated devices and the progress records of your choice, and explains every problem in the result.
- Demo app (`content-session-demo-app-<version>.apk`), "Count with Twiga": a counting game that shows every part of the session launch, including progress records with a reset. Its source in `demo-app/` is a sample for providers.
- Each release also publishes the library to GitHub Packages as `com.eidu:content-session-sdk:<version>` with a POM that lists its `androidx.annotation` dependency. Providers keep using the `.aar` attached to the release.

## [0.1.0] - 2026-11-24

First release, for the Kenya EdTech Testbed providers.

- `RunContentSessionRequest`, `LearningScopes`, `RunContentSessionResult`, `ContentSessionOutcome` and `ContentSessionLimits` for learning apps, implementing contract version 1 of the content session launch.
- `ContentSessionActivities` and `ContentSessionResultReader` in `com.eidu.integration.host`, for apps that launch content sessions.
