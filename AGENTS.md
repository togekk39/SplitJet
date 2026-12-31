# Working on SplitJet

SplitJet is an Android download manager for direct HTTPS links. Read [README.md](README.md) for shipped behavior and [ROADMAP.md](ROADMAP.md) for planned work. The roadmap is a plan. Implement the requested slice and keep unrelated milestones out of the change.

## Start here

- Use English for project descriptions, documentation, code comments, commit messages and pull requests. Preserve localized Android strings. The current UI is in Traditional Chinese.
- The app uses Java 17 and Android APIs 29–35 (minimum 29, compile and target 35). Keep the existing package and Gradle wrapper unless the task calls for a migration.
- Start with `sh scripts/codex.sh setup` from the repository root. Read [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) for Android prerequisites and cloud setup.
- Work in `app/src/main/java/io/github/togekk39/splitjet/`. Keep the transfer engine independent of Android so `tests/TransferTest.java` can run against loopback. The activity currently owns input, progress and MediaStore export.

## Preserve download correctness

- Keep production downloads HTTPS-only. Keep loopback HTTP in the host tests.
- Split only with a valid byte-range response, known length and a strong ETag. Validate the returned interval, total length, version and byte count before treating a segment as complete. Never combine versions or write a full response at a partial offset.
- Keep incomplete data private. Cancel or drain writers before publishing or deleting their target. A failed transfer must not appear as a successful download. Use scoped storage and user-selected locations.
- Avoid logging signed URLs, cookies, authorization headers and private file paths. Use synthetic data for tests and examples. Keep SDK paths, access tokens, signing keys and APKs out of Git.

## Verify the change

- Run `sh tests/run.sh` after engine changes. Add a deterministic failure case and a success case when changing range, retry or resume logic. Compare actual file contents, not just length.
- For Android or build changes run `sh scripts/codex.sh check`, or `sh scripts/codex.sh offline` after preparation. If the SDK is unavailable, state which checks remain and use the Android workflow when available.
- For lifecycle, notification or storage changes, exercise the relevant device cases in the roadmap. Record OS, device or emulator, steps and observed result. Distinguish a built APK from an installed and tested one.
- Finish with `git diff --check` and review the file list. Document user-visible changes in the README. Update roadmap status only when its acceptance criteria have evidence. Report failed and skipped checks explicitly.
