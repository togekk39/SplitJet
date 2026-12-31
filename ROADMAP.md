# SplitJet roadmap

[README](README.md) · [Development and device tests](docs/DEVELOPMENT.md) · [Android CI](https://github.com/togekk39/SplitJet/actions/workflows/android.yml)

The first stable release should let someone start a large download from a browser, lock the phone, lose connectivity, resume the same file and find one correct copy in their chosen folder.

## Where we are

**0.1.0-dev · prototype.** SplitJet accepts direct HTTPS links by paste or Android sharing. It offers 1, 2, 4 or 8 connections, defaults to 4, and falls back to one if a probe lacks usable range support or a strong ETag. It stages the file privately before copying it into MediaStore Downloads.

The [host suite](tests/TransferTest.java) covers four server behaviors at four requested connection counts. The [first CI build](https://github.com/togekk39/SplitJet/actions/runs/52946660950) produced a debug APK. Device acceptance remains open. Activity destruction cancels the job, cancellation can wait on a read, and export can briefly need twice the file size.

| Order | Target | User outcome | Depends on |
| --- | --- | --- | --- |
| P1 · Next | 0.2 | A failed or cancelled transfer never looks complete | Prototype |
| P2 | 0.3 | Downloads survive rotation, app switching and screen lock | P1 |
| P3 | 0.4 | Pause and safely resume after disconnection or process loss | P1, P2 |
| P4 | 0.5 | Manage a queue without exhausting connections or storage | P3 |
| P5 | 0.6 | Save to a chosen folder, including removable storage | P3 |
| P6 | 0.7 | Share links, understand progress and diagnose failures | P4, P5 |
| P7 | 1.0 | Install and upgrade a tested release | P1–P6 |

Targets indicate order, not dates. P4 and P5 can proceed independently once checkpoint recovery is stable. Check off work only with a linked test, build or device report.

## P1 · Transfer integrity and cancellation

- [ ] **P1.1 — Test the failure paths.** Extend the loopback server with a truncated segment, mismatched start or end, incorrect total, a weak ETag, a full response to a segment request and a stalled sibling. Include empty, one-byte and uneven-length files. Assert the exact failure reason where relevant.
- [ ] **P1.2 — Stop all writers on the first fatal error.** Replace the wait-for-all path in `Transfer.parallel` with completion-driven handling. Close active requests on cancellation, join workers before cleanup, and give the caller a single terminal result. Distinguish cancellation, network failure, storage failure and a changed file.
- [ ] **P1.3 — Guard publication.** Test cancellation during the final copy, insufficient storage and failed MediaStore publication. Reconcile abandoned pending entries owned by SplitJet. Keep existing user files untouched.

**Acceptance.** Compare successful downloads byte for byte at 1, 2, 4 and 8 connections. Prove simultaneous range requests with a server-side barrier. In a controlled stalled-read test, cancellation and sibling failure must stop writes within two seconds. A version mismatch or malformed segment must produce no visible file. Exercise the export failure paths on Android.

**First Codex task**

> Implement P1.1 in the host suite. Start with a truncated segment and a server returning HTTP 200 after a successful range probe. Use deterministic fixtures and bounded waits. Assert that an interrupted segment cannot be accepted as complete. Preserve all 16 baseline cases. Run the host suite and report any behavior that needs a separate P1.2 fix. Leave the Android UI unchanged.

## P2 · Background transfers

- [ ] Move job ownership out of `MainActivity`. Give each transfer a stable ID and expose observable progress and terminal state to the UI.
- [ ] Use a supported user-initiated Android background mechanism for each supported API level. Handle notification permission, execution limits and system stops. Provide progress, cancel and return-to-app actions.
- [ ] Separate downloading, finalizing and completion. Make duplicate cancel requests harmless and avoid duplicate publications after a UI reconnect.

**Acceptance.** On API 29 and a current Android device, start a slow download, rotate twice, go Home, lock the screen for five minutes and reopen. Verify one job, one output with the expected SHA-256 and no stale notification. Repeat with notification permission denied where applicable. A system stop must lead to a visible, recoverable state.

## P3 · Pause, retry and resume

- [ ] Persist job metadata, representation identity, private staging location and committed byte ranges. Save checkpoints only after their corresponding bytes are durable. Keep resumable files out of evictable cache storage.
- [ ] Revalidate the resource before reusing data. For an incompatible validator, length, redirect target or range response, discard unsafe ranges and offer a clean restart. Never append an unexpected full response to a partial file.
- [ ] Add pause and resume controls to the UI and notification. Bound retries, use backoff with jitter, honor `Retry-After`, and ask for a fresh link when authorization expires. Redact sensitive URLs from logs.

**Acceptance.** Pause at several offsets, drop the connection and terminate the process in separate runs. Reopen, resume and compare the file hash. Inspect the server request log to confirm durable ranges were skipped. Change the ETag without changing the length and verify that no old bytes survive a restart. Confirm retry limits for repeated 429 and 503 responses.

## P4 · Queue and connection controls

- [ ] Persist queued, active, paused, failed and completed jobs. Add priority, retry, pause-all and an explicit distinction between removing a record and deleting a file.
- [ ] Separate simultaneous files from connections per file. Enforce global and per-host limits, respect Wi-Fi-only or metered policies, and offer a bandwidth cap.
- [ ] Benchmark fixed connection counts before introducing adaptive splitting. Record useful throughput, retransmitted bytes, CPU time and memory under identical server and network conditions.

**Acceptance.** Queue ten jobs on two hosts with a two-file limit and a four-connection global limit. Measure simultaneous requests, including probes. Pause one job, change networks and restart the app. Confirm budget compliance, queue order, no starvation, no duplicate output and correct hashes. Publish measured results without promising a fixed speedup.

## P5 · Storage and removable SD cards

- [ ] Keep Downloads as the default. Add a system folder picker with persistable URI access where supported. Support internal folders and removable SD cards without all-files access.
- [ ] Check available space where the provider allows it. Account for staging plus export. Use a single private pending destination when safe random access is supported. Preserve a staging path for sequential-only providers.
- [ ] Sanitize suggested filenames, handle collisions explicitly and recover from a removed volume or revoked grant without silently changing the destination.

**Acceptance.** Test a file larger than 4 GiB on a compatible filesystem, duplicate names, insufficient space, revoked access, and card removal during export. On a physical SD-capable phone such as a Galaxy A55, reinsert the card and retry. Confirm a single correct file, unchanged neighboring files and clear recovery choices on failure.

## P6 · Everyday use and accessibility

- [ ] Preview the filename, source host, destination and connection settings before starting. Extract a shared link from surrounding text and ask the user to choose when several URLs are present.
- [ ] Show actual connections, downloaded bytes, speed, ETA when meaningful, fallback reason and actionable errors. Keep progress usable with unknown lengths. Add search and filters for completed and failed jobs.
- [ ] Move UI text into Android resources. Preserve Traditional Chinese (Taiwan), add English and check dark mode, large fonts and TalkBack. Keep project documentation in English.

**Acceptance.** Share from Firefox and a Chromium-based browser. Test redirects, expiring links, missing content length and Unicode filenames. Verify clear status at 200% font scale, accessible controls and no URL tokens in notifications or diagnostic exports.

## P7 · Stable release

- [ ] Run regression tests on API 29, API 33 and the latest supported Android version. Include a physical device, a long transfer, limited storage, process recovery and an upgrade with queued work.
- [ ] Review permissions, exported components, dependencies, retention of download history and credential handling. Document how to clear history and private staging data.
- [ ] Prepare a signed release with an upgrade-compatible signing process, checksums, release notes, license notices and installation instructions. Keep signing material outside the repository. Publish only after release approval.

**Acceptance.** Record the commit, CI run, device matrix, known issues and results for each gate. Verify installation and upgrade, including preservation of paused jobs and existing files. Resolve all known corruption, credential exposure and unintended deletion bugs before tagging 1.0.

## Later candidates

Evaluate scheduled downloads, import/export of URL lists, optional authenticated sessions and public non-DRM HLS/DASH downloads after the core is reliable. Each needs its own privacy, storage and failure tests. A built-in browser is a separate product decision.
