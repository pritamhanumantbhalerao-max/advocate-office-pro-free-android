# Advocate Office PRO — Free Android
Application ID: in.advocateoffice.pro.free. Requires Android Studio, JDK 17+, SDK 36, AGP 8.13.2 and Gradle 8.13. Open this repository root as an Android Studio project.
- Default `adsMode=test`: official Google demo app/unit ID, optional test banner. No earnings.
- `-PadsMode=off`: omit the advertising section.
- `-PadsMode=live -PadsApproved=true -PadmobAppId=... -PadmobBannerId=...`: only after AdMob approval, published UMP privacy messages, policy review, actual matching IDs and verified privacy contact. Build blocks sample IDs in live mode and disables live debug variants. The approval flag is an operator acknowledgement, not an automated provider verification.
- Live builds request up-to-date UMP consent, present required choices, fail closed on errors and request advertising only when UMP allows. The office button works without advertising. No customer or legal office data is passed to either SDK. Device and network information may be processed by Google.
- Build APKs with Android Studio or Gradle 8.13 (assembleDebug in test/off mode). Test on real Android devices: banner label, network failure, rotation, app switch, privacy consent acceptance/denial and revocation, sign-in, data and alerts. Sign an AAB for Play, complete Play Data safety and privacy requirements, verify account/app/ad-unit approvals. Never click live ads on your own app.
- After signed build, generate assetlinks.json using node make-assetlinks.mjs with the actual certificate fingerprint and destination public/.well-known/assetlinks.json. The website must expose this file anonymously for Trusted Web Activity verification; a private site may fall back to a custom tab.
- Store listing, signing, testing and actual APK/AAB are not included in the website deployment.

This build uses Android 7.0 (API 24) minimum because Android Browser Helper 2.7.4 requires it. The test-only GitHub Actions workflow assembles and verifies a debug APK with Google demo IDs. It is not a signed Play release and does not connect a live AdMob account. The private workspace's audience is unchanged; only authorised users can open it.
