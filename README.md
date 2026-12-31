# SplitJet

An open-source Android download manager for direct HTTPS links. Android 10+ · Apache-2.0 · early development

Paste a URL or share one from your browser. Select 1, 2, 4 or 8 connections and use the download button to save the file to Downloads. The first UI is in Traditional Chinese.

## How it works

The default is four connections. SplitJet probes byte zero and requires a valid range response with a strong ETag before splitting. Each worker writes to a separate offset in one temporary file and checks the response range, length and ETag. Servers that ignore the probe or omit a strong validator use one connection. If a segment fails validation, the download fails and you can retry with one connection.

Completed files are copied to Android Downloads through MediaStore. Allow space for both the temporary file and the final copy. No broad storage permission is requested.

## Development

Use JDK 17, Gradle 8.9 and Android SDK 35. Run `sh tests/run.sh` for the local HTTP integration suite, then `gradle assembleDebug`. GitHub Actions runs both and uploads the debug APK.

## Current limits

One foreground transfer at a time. Closing or recreating the activity, including rotation, cancels the transfer. Keep the screen open. Cancellation may wait for an outstanding network read. Authenticated browser sessions, persistent queues and resume are not implemented.

Next priorities are background transfers with notification controls, resumable segments with version checks, and user-selected destinations including removable storage.
