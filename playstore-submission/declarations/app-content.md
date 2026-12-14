# App content declarations: VoiceFlow

Play Console → Policy → App content.

| Declaration | Answer | Notes |
|---|---|---|
| Privacy policy | https://michaelsam94.github.io/VoiceFlow/privacy-policy.html | Live. Settings links to this URL. GitHub Pages is case-sensitive: `VoiceFlow`, not `voiceflow`. |
| Ads | **No** | No ad SDKs in the build |
| App access | **All functionality is available without special access** | No login. Note for reviewers: cloud AI needs the release build's App Check (reCAPTCHA key) to be registered in Firebase. Otherwise cloud processing fails during review. |
| Content rating (IARC) | Category: **Utility, Productivity, Communication or Other**. Violence, sexuality, language, drugs, gambling: No. User-generated content shared with other users: **No**. Shares location: No. Digital purchases: No. | Expected rating: Everyone / PEGI 3 |
| Target audience | **18+** (or 13+ if you prefer). Do not select under 13. | Expense tracking and meetings suit adults, and selecting under 13 brings in the Families policy |
| News app | No | |
| COVID-19 apps | No | |
| Data safety | See data-safety.md | |
| Government app | No | |
| Financial features | **None**. If the form lists a personal budgeting or expense-tracking option, select only that. It needs no licence. | The app has no payments, loans, banking or crypto |
| Health | No | |
| Advertising ID | **No**. The app does not use the advertising ID. | No AD_ID permission in the manifest. After the first build, confirm in the merged manifest that no library adds it. |
| Sensitive permissions | None restricted. See permissions.md | |
| Foreground service types | None | |
| Account deletion | Not applicable (no accounts) | |

## Store settings
- App or game: **App**. Category: **Productivity**
- Tags (up to 5): Note taking, Productivity, Voice recorder, To-do list, Budgeting
- Contact email: michael@softeratech.com (shown publicly)
- Website: https://michaelsam94.github.io/VoiceFlow/
- Free. No in-app purchases.
