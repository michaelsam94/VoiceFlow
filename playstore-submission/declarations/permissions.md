# Permissions: VoiceFlow

| Permission | Restricted on Play? | Justification |
|---|---|---|
| `RECORD_AUDIO` | No (dangerous runtime permission, no Play declaration) | Core feature: recording voice memos and meetings. Requested only when the user starts a recording. Disclose it in Data safety (Audio). |
| `INTERNET` | No | Cloud AI processing through Firebase AI Logic, and App Check |
| `ACCESS_NETWORK_STATE` | No | Detects offline state so notes are saved for later processing |
| `<queries>` RecognitionService | No | Finds the device's speech-to-text service. It is a scoped query, not QUERY_ALL_PACKAGES. |

No SMS, call log, location, storage, `QUERY_ALL_PACKAGES`, exact alarm, full-screen intent, accessibility or foreground service permissions are used, so no permission declaration forms or demo videos are needed.

The app declares no foreground service. Android 14+ won't let it keep using the mic in the background, so test what happens to a recording when the user switches apps. If you later add background recording, you'll need a `microphone` foreground service type and a Play declaration with a demo video.
