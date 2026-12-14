# Data safety: answers for VoiceFlow

Play Console → Policy → App content → Data safety.

Based on the code: the app has no accounts, analytics, ads or crash reporting. Notes live in a local Room database. Data leaves the device only through **Firebase AI Logic (Gemini)** when a note is processed in the cloud, and **Firebase App Check**.

## Overview
| Question | Answer |
|---|---|
| Does the app collect or share any required user data types? | **Yes** (cloud AI processing sends user content to Google) |
| Is all user data encrypted in transit? | **Yes** (Firebase uses HTTPS only; no cleartext traffic in the manifest) |
| Do you provide a way for users to request that their data is deleted? | **No.** You keep no copy, and notes are deleted on the device. Optionally answer Yes and point to the support email. |
| Account creation methods | **None** (my app does not allow users to create an account) |
| Independent security review | No |

## Data types
"Collected" means sent off the device, even to a service provider. Google acts as a service provider here, so this is **not "shared"**.

| Category → type | Collected | Shared | Processed ephemerally | Required / optional | Purposes | Source |
|---|---|---|---|---|---|---|
| Audio → Voice or sound recordings | Yes | No | See note ⚠️ | Optional (users can pick Strict Offline Shield) | App functionality | `SmartHybridAiRouter` sends the .m4a to Gemini when there is no transcript |
| App activity → Other user-generated content (transcripts of notes) | Yes | No | See note ⚠️ | Optional | App functionality | `SmartHybridAiRouter` sends the transcript to Gemini |
| Device or other IDs | Yes | No | No | Required (when cloud is used) | Fraud prevention, security and compliance | Firebase App Check / Firebase Installations |

Not collected: name, email, location, contacts, photos, files, calendar, financial info, app interactions, crash logs, diagnostics. Expenses, tasks and events are derived on-device or returned by Gemini, then stored only locally.

⚠️ **Ephemeral processing, and a policy point to check.** `Firebase.ai` defaults to the **Gemini Developer API** backend. Google's Gemini API terms treat paid and unpaid use differently: on unpaid (free-tier) projects, Google may use prompts and responses to improve its products. Check the billing plan of your Firebase project:
- **Paid (Blaze) Gemini Developer API, or the Vertex AI backend:** you can reasonably answer "processed ephemerally = Yes". The privacy policy wording is fine as is.
- **Free tier:** answer **No** to ephemeral. Add a sentence to privacy-policy.html section 3 saying Google may use content sent to its free Gemini API to improve its services. Better still, move the project to a paid plan before launch.

Before submitting, verify the Firebase rows against Google's own Play disclosure page: https://firebase.google.com/docs/android/play-data-disclosure
