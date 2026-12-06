# FormPilot implementation status

Status reflects code present in this workspace; no Android build or device run has been completed.

| Area | Status | Notes |
|---|---|---|
| Android project, Compose UI, Gradle configuration | IMPLEMENTED BUT NOT TESTED | Android project and CI workflow created; build tools are unavailable in the current environment. |
| PIN lock | IMPLEMENTED BUT NOT TESTED | Local PIN setup/unlock, salted PBKDF2-HMAC-SHA256, persistent retry delays, and five-minute background lock. Biometric unlock and change-PIN are not implemented. |
| Encrypted beneficiary storage | IMPLEMENTED BUT NOT TESTED | Room stores AES-GCM ciphertext; AES key is generated in Android Keystore. No migration beyond the initial schema exists yet. |
| Beneficiary management | PARTIALLY IMPLEMENTED | Structured create/edit/search/delete, duplicate detection, masked list NIN, and explicit verification. Filters, record history, registration states, and full field set (postal box/comments history) are incomplete. |
| Document import and OCR | PARTIALLY IMPLEMENTED | Image Photo Picker and ML Kit text recognition are implemented; files are encrypted at rest. CameraX, crop/rotate/enhance, quality checks, categorisation, and source-linked field extraction are absent. |
| AI provider integration | PARTIALLY IMPLEMENTED | Gemini key can be stored encrypted and connection-tested without sending beneficiary data. AI extraction, explicit consent flow, response validation, model selection, and rate-limit handling are not implemented. |
| Universal form engine | PARTIALLY IMPLEMENTED | Live DOM inspection reports form structure without reading field values. Mapping, change detection, populating, dropdown sequencing, and read-back verification are not implemented. |
| SEGOP adapter and browser | PARTIALLY IMPLEMENTED | WebView is HTTPS-only and restricted to `segop.mglsd.go.ug`; manual sign-in, marker check, and read-only inspection are present. Marker reliability and live compatibility are unverified. |
| Automatic form submission | NOT IMPLEMENTED | Intentionally excluded. Users must review and submit manually on the website. |
| Tests | IMPLEMENTED BUT NOT TESTED | Unit tests cover field validation and duplicate matching; no test command could run without Java/Gradle. |
| APK / ZIP artifacts | BLOCKED BY EXTERNAL ACCESS | JDK, Gradle, and Android SDK were absent, preventing a debug APK build. Source ZIP can be generated separately. |

## Next required work

1. Install JDK 17 and Android SDK Platform 35, then run the Gradle unit tests and debug build.
2. Resolve any compile or runtime issues found by those checks.
3. Add tests for encryption, PIN lockout, Room behavior, OCR, and WebView navigation.
4. Implement consent-based AI, richer document capture, website profile/mapping persistence, and safely gated form population.
5. Test SEGOP only with an authorised account; never submit test data.
