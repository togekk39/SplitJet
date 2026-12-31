# SplitJet development environment

[Overview](../README.md) · [Roadmap](../ROADMAP.md) · [Agent instructions](../AGENTS.md)

## Fast start

From a clean checkout on Linux or macOS with a JDK, run the following command.

```sh
sh scripts/codex.sh setup
```

This checks for a compiler, runs the transfer tests and reports SDK availability. It does not install software or contact external servers. The suite binds a temporary port on 127.0.0.1 and removes its temporary classes. Expect four groups to pass, each with 1, 2, 4 and 8 requested connections.

| Command | When to use it | Required result |
| --- | --- | --- |
| `sh tests/run.sh` | Transfer engine edits | Range, ignored range, missing validator and changed version pass |
| `sh scripts/codex.sh prepare` | Online Android setup or dependency changes | Install missing SDK packages using sdkmanager, run full checks and populate caches |
| `sh scripts/codex.sh check` | Normal Android development | Host tests, Gradle unit test task, debug lint and a nonempty debug APK |
| `sh scripts/codex.sh offline` | Prepared workspace | Same checks with Gradle dependency resolution offline |

The standalone suite supplies the current transfer tests. The Gradle unit test task alone may report `NO-SOURCE`. Neither command runs a device.

## Android prerequisites

Use JDK 17 for parity with CI. The repository pins Android Gradle Plugin 8.7.3 and Gradle 8.9. The wrapper verifies the distribution against its [published SHA-256](https://gradle.org/release-checksums/). A system Gradle installation is unnecessary.

1. Install Android SDK Platform 35 and Build Tools 34.0.0 through Android Studio or install the [Android command-line tools](https://developer.android.com/tools/sdkmanager) in a writable SDK. Use an SDK whose required licenses have been reviewed and accepted by its operator.
2. Set `JAVA_HOME` to the JDK and `ANDROID_HOME` to the SDK root in the environment. The helper also checks `ANDROID_SDK_ROOT` and common Linux and macOS paths. If both variables exist they should agree. Keep machine-specific paths outside Git.
3. Run `sh scripts/codex.sh prepare`. If packages are missing, the helper looks for `cmdline-tools/latest/bin/sdkmanager` or `sdkmanager` on PATH. It never answers license prompts. Resolve any missing license or SDK package in SDK Manager, then rerun the command.
4. Run `sh scripts/codex.sh offline` under the same user and Gradle cache. The first wrapper launch needs the distribution. Gradle's offline flag controls dependency resolution after the wrapper starts. Prepare again if the cache is empty, the toolchain changes or a new dependency is added.

Find the APK at `app/build/outputs/apk/debug/app-debug.apk` and the lint report at `app/build/reports/lint-results-debug.html`. The [Android workflow](https://github.com/togekk39/SplitJet/actions/workflows/android.yml) prepares the environment, cleans the app build, rebuilds with offline dependency resolution and uploads `SplitJet-debug`. A debug artifact is for testing.

## Codex

**Desktop worktrees.** Open the repository root. The [local environment](../.codex/environments/environment.toml) runs the fast setup for new worktrees and defines actions for transfer tests, Android checks and cached checks. The action commands need a POSIX shell. On native Windows, use WSL for the scripts or run `gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` for the Gradle portion.

**Cloud.** A reusable [Codex Cloud environment](https://learn.chatgpt.com/docs/environments/cloud-environments) has its own settings. Select `togekk39/SplitJet` and use the repository root as the working directory. No project secrets, signing material, background server or startup service are needed.

| Setting | Recommended value |
| --- | --- |
| Name and access | SplitJet, private to the developer |
| Runtime | Linux, JDK 17, Android SDK with command-line tools and the packages above |
| Install script | `sh scripts/codex.sh prepare` |
| Verification after preparation | `sh scripts/codex.sh offline` |
| JVM-only alternative | `sh scripts/codex.sh setup` when no Android SDK is available |

Allow package downloads during preparation for the Gradle distribution and redirects, Google Maven, the Android SDK and Maven Central. Keep the SDK and Gradle cache in the prepared environment. Verify the offline command before publishing a full Android environment. For a JVM-only environment, rely on CI for Android validation and label it accordingly.

## Device smoke test

1. Install the debug build on a test device. Share a direct HTTPS URL for a controlled file and confirm the URL is correct before starting.
2. Download it once with one connection and once with four from a range-capable server with a strong ETag. Compare each saved file with the source by SHA-256. Check the actual connection count.
3. Try a server that ignores ranges. Verify one correct file and a single connection.
4. Cancel a slow transfer and inspect Downloads for partial output. Record rotation and app-switch behavior separately. The current build cancels on activity destruction.
5. Record the commit, OS version, device, file size, result and any failures. Remove signed query strings and credentials from reports.
