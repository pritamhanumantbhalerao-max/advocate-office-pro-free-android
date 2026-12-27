# Advocate Office PRO — Free Android
Application ID: in.advocateoffice.pro.free. Requires Android Studio, JDK 17+, SDK 36, AGP 8.13.2 and Gradle 8.13. Open this repository root as an Android Studio project.
Version 2.4.9 removes advertising SDKs, consent prompts and native banner space. The guide shortcut shares the refresh toolbar. Build with Gradle 8.13 :app:assembleDebug.
- After signed build, generate assetlinks.json using node make-assetlinks.mjs with the actual certificate fingerprint and destination public/.well-known/assetlinks.json. The website must expose this file anonymously for Trusted Web Activity verification; a private site may fall back to a custom tab.
- Store listing, signing, testing and actual APK/AAB are not included in the website deployment.

Minimum Android 7.0 (API 24).

## Version 2.3.0 — premium Android welcome screen
- Navy/gold native screen, scales-of-justice logo, platform splash screen, system-bar/cutout insets, scrolling content and adaptive test banner.
- Existing application ID, TWA office URL, privacy URL, and consent gates are unchanged. The web dashboard is not bundled or redesigned by this native update.
- The CI artifact contains an installable debug APK, unsigned release APK and unsigned release AAB, checksums and build notes. A new runner may generate a different debug certificate: an existing test install may require uninstall/reinstall. Do not remove any locally stored data without checking backups.
- For owner-controlled signing, set AOP_SIGNING_STORE_FILE (absolute path to existing upload keystore), AOP_SIGNING_STORE_PASSWORD, AOP_SIGNING_KEY_ALIAS and AOP_SIGNING_KEY_PASSWORD in a secure local environment, then run `gradle --no-daemon -PadsMode=test :app:assembleRelease :app:bundleRelease`. Do not commit credentials or the keystore. Verify the APK with apksigner and AAB with jarsigner. Use the same signing identity for upgrades; Play App Signing may use a different distribution certificate for assetlinks.json.
- Before production: verify the actual device login, cases, invoices, privacy page, rotation, large fonts, small displays, consent and ad failure. Confirm TWA asset links and AdMob/Play readiness. Do not publish the unsigned candidates.


## Version 2.4.4 — eCourts export link
In eCourts Services, refresh My Cases and export to device storage. In AdvPro, sign in, open Cases and select Connect export file. Grant read-only access to the chosen TXT/JSON document. Opening the AdvPro app checks the file and appends new CNRs only; Sync now checks manually. Re-export in eCourts to update the source file. If the provider replaces or moves the file, reconnect. Disconnect releases the grant. No access to eCourts private storage, no background court scraping, and no paid API. Existing records and notes are untouched. A single link is account-bound on the device; the user must explicitly reconnect when changing accounts.
