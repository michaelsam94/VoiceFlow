# Play Store submission report — VoiceFlow
Generated 14 Dec 2026 · package `com.michaelsam94.voiceflow` · versionCode 2 (1.0.1) · targetSdk 36 · minSdk 24

## Done by this run
- Upload key: `/Users/michael/Desktop/VoiceFlow/my-upload-key.jks` — alias `upload`, valid until 1 May 2054. Passwords only in `/Users/michael/Desktop/VoiceFlow/upload-key.properties` (not copied here).
- Certificate SHA-1: `F9:77:20:F2:B8:5D:C5:36:09:A9:D0:BB:F3:C6:A0:F6:2E:DA:53:2E`
- Certificate SHA-256: `62:AD:26:4B:29:E5:1F:11:4F:15:C7:1F:08:BC:A3:33:51:C0:12:15:18:AD:0B:B8:EF:98:25:A7:5F:EF:12:67`
- Release bundle: `app/build/outputs/bundle/release/app-release.aab` — `jarsigner -verify` OK. Signed with the upload key (v2 on the APK).
- Privacy policy: https://michaelsam94.github.io/VoiceFlow/privacy-policy.html — HTTP 200 on 14 Dec 2026
- README: `README.md` with the six phone screenshots, pushed to `main`
- Workflows: `.github/workflows/release-apk.yml`, `.github/workflows/play-publish.yml` (bundle, release notes, en-US and ar listing, icon, feature graphic, phone screenshots, privacy URL, Data safety)
- Actions secrets set: `KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`, `KEY_ALIAS` (values not copied here). `PLAY_SERVICE_ACCOUNT_JSON` is not set.

## 1. Audit
| Severity | Finding | Status |
|---|---|---|
| ✅ | targetSdk 36, versionCode 2, versionName 1.0.1. The audit script could not parse the Kotlin DSL, so `audit.json` shows nulls and a false “no signingConfig” error. `app/build.gradle.kts` has a release `signingConfig`, and the AAB verifies. | OK |
| ✅ | Release build is not debuggable. No `.so` libraries in the project (the native-code warning is a false positive). | OK |
| ✅ | `RECORD_AUDIO`, `INTERNET`, `ACCESS_NETWORK_STATE` only. No restricted Play permissions. | OK |
| 🟠 WARN | R8 minification is off. The app works; the AAB is larger and there is no mapping.txt. | Optional |
| 🟠 WARN | `google-services.json` was pointed at `com.michaelsam94.voiceflow`, but its Firebase app id still belongs to the old Android app. On-device Gemini Nano worked on a test phone. Cloud AI and App Check will fail until this package and the upload SHA-1 are registered in Firebase. | **You**: Firebase console |
| 🟡 INFO | `allowBackup=true`. The privacy policy discloses Android backup. | OK |
| 🟡 INFO | The audit listed Firebase Auth, Firestore, and Google Sign-In. Those dependencies are commented out. Services actually in the app: Firebase AI Logic (Gemini), Firebase App Check, ML Kit GenAI / Gemini Nano, and the system speech recognizer. | OK |
| 🟡 INFO | Publisher on the privacy page is **Michael**. If the Play developer account’s legal name is different, change the policy to match it exactly. | **You**: only if the account name is not Michael |

## 2. Hosted pages (GitHub Pages)
The name `michaelsam94/voiceflow` is already the app repository, so the site was published on the `gh-pages` branch. `main` was not changed.
- Privacy policy: https://michaelsam94.github.io/VoiceFlow/privacy-policy.html — verified 200 on 14 Dec 2026
- Home: https://michaelsam94.github.io/VoiceFlow/
- Account deletion: not required (no accounts)
- Repo: https://github.com/michaelsam94/VoiceFlow (branch `gh-pages`)

GitHub Pages for this repo is case-sensitive. `.../voiceflow/...` returns 404. The app’s Settings link uses `VoiceFlow`.

## 3. Asset inventory
| Asset | File | Spec check |
|---|---|---|
| App icon | graphics/icon-512.png | ✅ 512×512 RGBA |
| Feature graphic | graphics/feature-graphic.png | ✅ 1024×500, no alpha, title VoiceFlow |
| Phone screenshots | graphics/phone/ (6) | ✅ 1080×1920, captured on a device |
| Tablet screenshots | — | Not captured. The app is phone-first. |
| Listing text | listing/en-US, listing/ar | ✅ lengths |
| Release bundle | app/build/outputs/bundle/release/app-release.aab | ✅ signed with upload key |

`python3` validator: 0 errors, 0 warnings.

## 4. What you still do in Play Console
The README, the release-APK workflow, and the Play workflow are on `main`. **Publish to Play** uploads the AAB and release notes, then the English and Arabic listing, the icon, the feature graphic, the six phone screenshots, the contact email and website, and the Data safety form. Do not upload the AAB or paste the listing by hand. A second run needs a higher `versionCode`. The Play API has no privacy-policy field, so enter https://michaelsam94.github.io/VoiceFlow/privacy-policy.html once under App content → Privacy policy.
1. Back up `my-upload-key.jks` and `upload-key.properties` somewhere outside this computer. Losing them blocks later updates. Play App Signing should stay on; Google holds the app signing key.
2. In Firebase, add an Android app for `com.michaelsam94.voiceflow`, download a new `google-services.json`, and add the SHA-1 above to App Check and to any API key restriction.
3. Create the Play app once → name VoiceFlow, English (United States), App, Free. Category Productivity.
4. Play Console → Setup → API access → create a service account with release permission. Then `gh secret set PLAY_SERVICE_ACCOUNT_JSON --repo michaelsam94/VoiceFlow < account.json` (do not commit the file).
5. In App content, complete the one-time forms the API does not fill: content rating (IARC, Utility / Everyone), ads (No), target audience (18+), and the news, finance, and health declarations. Data safety is sent by the workflow.
6. Run **Publish to Play** on the `internal` track. Smoke-test from Play, including cloud AI after the Firebase step.
7. Run **Publish to Play** with track `production` only after internal testing. An organization account does not need the 12-tester closed test.
8. After approval, add the Play link to `site/index.html` and push the `gh-pages` branch.

## 5. Keep safe (not in any repo)
- `/Users/michael/Desktop/VoiceFlow/my-upload-key.jks` and `/Users/michael/Desktop/VoiceFlow/upload-key.properties` — back both up offline. Play App Signing holds the app signing key; this pair is the upload key. Losing it blocks later updates.
