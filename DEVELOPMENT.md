# Development notes

## Architecture

- `MainActivity` hosts a Compose application with Home, Records, Websites, and Settings sections.
- `FormPilotViewModel` owns the beneficiary UI state and dispatches database work off the main thread.
- `BeneficiaryRepository` serializes records to JSON and encrypts the payload before writing to Room.
- `SecureVault` owns the AES-GCM key in Android Keystore.
- `EncryptedDocumentStore` stores imported images under app-private storage as authenticated ciphertext.
- `PinSecurity` stores a salted PBKDF2-HMAC-SHA256 verifier and retry lockout state in private preferences.
- `GeminiKeyStore` encrypts a user-entered key with the Keystore AES key; `GeminiApiClient` only tests access to the model-list endpoint and never sends beneficiary data.
- `WebsiteScreen` provides the SEGOP/DMIS directory and a restricted SEGOP WebView. It does not install a JavaScript bridge, read form values, or submit forms. DMIS must remain unavailable until its official URL is confirmed.

## Local checks

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

Use fictional data for development. Keep `local.properties`, API credentials, real NINs, and real beneficiary documents out of source control. The WebView must remain HTTPS-only, host-restricted, and manual-submit only unless additional security review and authorised live-site testing are completed. Website cookies are retained by Android WebView and naturally scoped by each website's domain; do not clear them when navigating away.
