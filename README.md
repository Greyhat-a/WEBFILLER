# FormPilot

FormPilot is an Android application foundation for securely preparing beneficiary records and reviewing supporting documents before manual website registration. It is not a production-ready case-management system and has not been tested in an Android WebView against the live portals.

## Current functionality

- Local first-run PIN creation and unlock, with PBKDF2-HMAC-SHA256 PIN hashing, persisted failed-attempt delays, and a five-minute background auto-lock.
- Room persistence with beneficiary payloads encrypted using an AES-GCM key held by Android Keystore.
- Private document storage encrypted with the same Keystore-backed key.
- Structured beneficiary creation, editing, search, duplicate checks, masked NIN display, explicit verification, and deletion.
- Android Photo Picker import with on-device Google ML Kit text recognition and OCR text review.
- Gemini API-key storage encrypted by Android Keystore and a connection test that sends no beneficiary data.
- A Websites page for SEGOP and DMIS. Both open in an HTTPS-only, per-host-restricted WebView with manual sign-in, navigation controls, loading/error/offline states, and persistent WebView cookies scoped by website origin/domain.
- No automatic form submission; website credentials are not read or stored.

## Build

Toolchain: Gradle 8.9 (Gradle Wrapper), Android Gradle Plugin 8.7.3, Kotlin 2.0.21, JDK 17, and Android SDK Platform 35. Java and Kotlin bytecode target Java 17. JDK 21 was used for local Codespaces verification because JDK 17 is not installed there.

```bash
./gradlew --version
./gradlew tasks
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

On Windows PowerShell, use:

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

The APK output is `app/build/outputs/apk/debug/app-debug.apk`. The first Gradle run downloads the pinned Gradle distribution and Maven dependencies.

GitHub Actions runs the unit tests and debug build on pushes and pull requests to `main`, and uploads the APK as the `FormPilot-debug` workflow artifact.

## Important limitations

The debug build and unit tests have been verified locally. This confirms compilation and packaging, but does not replace installation/device testing. The existing SEGOP registration URL and user-provided DMIS dashboard URL both passed TLS verification and redirected to their respective login pages during endpoint checks; this is not Android WebView/device verification. See [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md) for what is implemented and what remains.

AI document interpretation, consent-gated extraction, camera capture, biometric unlock, configurable auto-lock duration, website profiles, mapping, form population, registration history, and verified live SEGOP compatibility are not implemented. OCR is on-device, but extracted text must be reviewed and manually entered into the structured fields. This project must not be used to submit real registrations until security, workflow, and live-site testing are completed.

The Gemini key screen encrypts a user-entered key on-device and tests API access without sending beneficiary data. Keys embedded in distributed APKs cannot be guaranteed secret; use a protected backend for production. Do not reuse a key shared in chat—revoke it and enter a replacement directly in the app.
