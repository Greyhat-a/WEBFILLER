# FormPilot implementation status

Status reflects code present in this workspace. The Gradle 8.9 build was verified with JDK 21 and Android SDK Platform 35; project source and bytecode targets remain Java 17. No device/runtime test has been completed.

| Area | Status | Notes |
|---|---|---|
| Android project, Compose UI, Gradle configuration | BUILD VERIFIED | `testDebugUnitTest` and `assembleDebug` complete with AGP 8.7.3 and Kotlin 2.0.21. |
| PIN lock | IMPLEMENTED BUT NOT TESTED | Local PIN setup/unlock, salted PBKDF2-HMAC-SHA256, persistent retry delays, and five-minute background lock. Biometric unlock and change-PIN are not implemented. |
| Encrypted beneficiary storage | IMPLEMENTED BUT NOT TESTED | Room stores AES-GCM ciphertext; AES key is generated in Android Keystore. No migration beyond the initial schema exists yet. |
| Beneficiary management | PARTIALLY IMPLEMENTED | Structured create/edit/search/delete, duplicate detection, masked list NIN, and explicit verification. Filters, record history, registration states, and full field set (postal box/comments history) are incomplete. |
| Document import and OCR | PARTIALLY IMPLEMENTED | Image Photo Picker and ML Kit text recognition are implemented; files are encrypted at rest. CameraX, crop/rotate/enhance, quality checks, categorisation, and source-linked field extraction are absent. |
| AI provider integration | PARTIALLY IMPLEMENTED | Gemini key can be stored encrypted and connection-tested without sending beneficiary data. AI extraction, explicit consent flow, response validation, model selection, and rate-limit handling are not implemented. |
| Universal form engine | PARTIALLY IMPLEMENTED | Live DOM inspection reports form structure without reading field values. Mapping, change detection, populating, dropdown sequencing, and read-back verification are not implemented. |
| Government websites | PARTIALLY IMPLEMENTED | SEGOP opens at the existing registration URL in a host-restricted HTTPS WebView with manual sign-in, Back/Forward/Refresh/Stop, loading/offline/error states, and persistent domain-scoped WebView cookies. Its existing URL responded and redirected to the SEGOP login page in an HTTP check; Android WebView/device compatibility remains unverified. DMIS is listed but cannot open because no official URL is present or verified. |
| Automatic form submission | NOT IMPLEMENTED | Intentionally excluded. Users must review and submit manually on the website. |
| Tests | PASSING | All 4 `BeneficiaryValidationTest` unit tests pass with a fresh test execution. |
| APK / ZIP artifacts | DEBUG APK BUILT | `app/build/outputs/apk/debug/app-debug.apk`; GitHub Actions uploads this APK as a workflow artifact. |

## Next required work

1. Install and test the app on supported Android devices.
2. Add tests for encryption, PIN lockout, Room behavior, OCR, and WebView navigation.
3. Implement consent-based AI, richer document capture, website profile/mapping persistence, and safely gated form population.
4. Confirm the official DMIS address with its operator before enabling it.
5. Test SEGOP only with an authorised account; never submit test data.
