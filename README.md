# SplitJet

[Roadmap](ROADMAP.md) · [Development and Codex setup](docs/DEVELOPMENT.md) · [Android builds](https://github.com/togekk39/SplitJet/actions/workflows/android.yml)

An open-source Android download manager for direct HTTPS links. Android 10+ · Apache-2.0 · early development

Paste a URL or share one from your browser. Select 1, 2, 4 or 8 connections and use the download button to save the file to Downloads. The first UI is in Traditional Chinese.

## How it works

The default is four connections. SplitJet probes byte zero and requires a valid range response with a strong ETag before splitting. Each worker writes to a separate offset in one temporary file and checks the response range, length and ETag. Servers that ignore the probe or omit a strong validator use one connection. If a segment fails validation, the download fails and you can retry with one connection.

Completed files are copied to Android Downloads through MediaStore. Allow space for both the temporary file and the final copy. No broad storage permission is requested.

## Development

Run `sh scripts/codex.sh setup` for the local transfer tests. For Android, use JDK 17 and Android SDK Platform 35 with Build Tools 34.0.0. Run `sh scripts/codex.sh prepare` once, then `sh scripts/codex.sh check`. The wrapper pins Gradle 8.9.

See the [development guide](docs/DEVELOPMENT.md) for cached builds and device checks, and [AGENTS.md](AGENTS.md) for coding instructions. GitHub Actions also builds and uploads the debug APK.

## Current limits

One foreground transfer at a time. Closing or recreating the activity, including rotation, cancels the transfer. Keep the screen open. Cancellation may wait for an outstanding network read. Authenticated browser sessions, persistent queues and resume are not implemented.

The [roadmap](ROADMAP.md) starts with transfer integrity, background operation and safe resume, then covers queues and removable storage.
