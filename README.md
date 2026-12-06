# FormPilot

FormPilot is an Android application foundation for securely preparing beneficiary records and reviewing supporting documents before manual website registration. It is not a production-ready case-management system and has not been tested against the live SEGOP portal.

## Current functionality

- Local first-run PIN creation and unlock, with PBKDF2-HMAC-SHA256 PIN hashing, persisted failed-attempt delays, and a five-minute background auto-lock.
- Room persistence with beneficiary payloads encrypted using an AES-GCM key held by Android Keystore.
- Private document storage encrypted with the same Keystore-backed key.
- Structured beneficiary creation, editing, search, duplicate checks, masked NIN display, explicit verification, and deletion.
- Android Photo Picker import with on-device Google ML Kit text recognition and OCR text review.
- Gemini API-key storage encrypted by Android Keystore and a connection test that sends no beneficiary data.
- An HTTPS-only WebView restricted to the SEGOP host, manual sign-in, visible-page signed-in marker check, and read-only form structure inspection.
- No automatic form submission; website credentials are not read or stored.

## Build

Requirements: JDK 17 and Android SDK Platform 35. From Windows PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

The APK output is `app\build\outputs\apk\debug\app-debug.apk`. The first Gradle run downloads Gradle and Maven dependencies.

## Important limitations

The current environment used to create this project did not have Java, Gradle, or the Android SDK installed, so a local APK could not be built or runtime-tested. See [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md) for what is implemented and what remains.

AI document interpretation, consent-gated extraction, camera capture, biometric unlock, configurable auto-lock duration, website profiles, mapping, form population, registration history, and verified live SEGOP compatibility are not implemented. OCR is on-device, but extracted text must be reviewed and manually entered into the structured fields. This project must not be used to submit real registrations until security, workflow, and live-site testing are completed.

The Gemini key screen encrypts a user-entered key on-device and tests API access without sending beneficiary data. Keys embedded in distributed APKs cannot be guaranteed secret; use a protected backend for production. Do not reuse a key shared in chat—revoke it and enter a replacement directly in the app.
