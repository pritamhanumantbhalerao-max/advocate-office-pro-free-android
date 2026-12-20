# Advocate Office PRO — Free Android
Application ID: in.advocateoffice.pro.free. Requires Android Studio, JDK 17+, SDK 36, AGP 8.13.2 and Gradle 8.13. Open this repository root as an Android Studio project.
- Default `adsMode=test`: official Google demo app/unit ID, optional test banner. No earnings.
- `-PadsMode=off`: omit the advertising section.
- `-PadsMode=live -PadsApproved=true -PadmobAppId=... -PadmobBannerId=...`: only after AdMob approval, published UMP privacy messages, policy review, actual matching IDs and verified privacy contact. Build blocks sample IDs in live mode and disables live debug variants. The approval flag is an operator acknowledgement, not an automated provider verification.
- Live builds request up-to-date UMP consent, present required choices, fail closed on errors and request advertising only when UMP allows. The office button works without advertising. No customer or legal office data is passed to either SDK. Device and network information may be processed by Google.
- Build APKs with Android Studio or Gradle 8.13 (assembleDebug in test/off mode). Test on real Android devices: banner label, network failure, rotation, app switch, privacy consent acceptance/denial and revocation, sign-in, data and alerts. Sign an AAB for Play, complete Play Data safety and privacy requirements, verify account/app/ad-unit approvals. Never click live ads on your own app.
- After signed build, generate assetlinks.json using node make-assetlinks.mjs with the actual certificate fingerprint and destination public/.well-known/assetlinks.json. The website must expose this file anonymously for Trusted Web Activity verification; a private site may fall back to a custom tab.
- Store listing, signing, testing and actual APK/AAB are not included in the website deployment.

This build uses Android 7.0 (API 24) minimum because Android Browser Helper 2.7.4 requires it. The test-only GitHub Actions workflow assembles and verifies a debug APK and builds unsigned release APK/AAB candidates with Google demo IDs. It is not a signed Play release and does not connect a live AdMob account. The private workspace's audience is unchanged; only authorised users can open it.

## Version 2.3.0 — premium Android welcome screen
- Navy/gold native screen, scales-of-justice logo, platform splash screen, system-bar/cutout insets, scrolling content and adaptive test banner.
- Existing application ID, TWA office URL, privacy URL, and consent gates are unchanged. The web dashboard is not bundled or redesigned by this native update.
- The CI artifact contains an installable debug APK, unsigned release APK and unsigned release AAB, checksums and build notes. A new runner may generate a different debug certificate: an existing test install may require uninstall/reinstall. Do not remove any locally stored data without checking backups.
- For owner-controlled signing, set AOP_SIGNING_STORE_FILE (absolute path to existing upload keystore), AOP_SIGNING_STORE_PASSWORD, AOP_SIGNING_KEY_ALIAS and AOP_SIGNING_KEY_PASSWORD in a secure local environment, then run `gradle --no-daemon -PadsMode=test :app:assembleRelease :app:bundleRelease`. Do not commit credentials or the keystore. Verify the APK with apksigner and AAB with jarsigner. Use the same signing identity for upgrades; Play App Signing may use a different distribution certificate for assetlinks.json.
- Before production: verify the actual device login, cases, invoices, privacy page, rotation, large fonts, small displays, consent and ad failure. Confirm TWA asset links and AdMob/Play readiness. Do not publish the unsigned candidates.

## Version 2.4.0 — public Free Edition and verified AdMob configuration
- Welcome and OTP/login open the independent public Free Edition at https://advocate-office-public-free.onrender.com/login.html. The private office stays ad-free. The public developer website serves /app-ads.txt for the configured publisher.
- Ads are restricted to the native educational Practice Guide. The welcome/navigation screen and authenticated workspace never request advertisements. The Google demo IDs remain the default in test mode; the actual app ID and banner unit now have matching release-only defaults in live mode.
- Production requests remain DISABLED until the store listing and app-ads.txt have been verified, Google app readiness review approved, required UMP messages published, privacy policy and store disclosure checked, and owner-approved signing completed. Do not set adsApproved=true before those steps. Test APKs generate no revenue.
