# Publishing checklist (Myket / Bazaar / other stores)
I could not verify each store's current rules; confirm them in the store's developer docs before submitting.

1. Signing: `keytool -genkeypair -v -keystore novexa-release.jks -alias novexa -keyalg RSA -keysize 2048 -validity 10000`,
   copy `keystore.properties.example` to `keystore.properties`, fill it in, keep the .jks backed up (losing it blocks updates).
2. Build: `./gradlew assembleRelease` -> `app/build/outputs/apk/release/app-release.apk` (Iranian stores take APK; AAB: `bundleRelease` for Google Play).
3. Likely review risks:
   - The word "Kali" is a trademark of OffSec; the name NOVEXA KALI may be rejected or need permission. Safer: "NOVEXA Linux Lab".
   - Hacking-tool category: describe it as a Linux virtual machine for learning and authorised security testing (the app already shows a terms dialog on first run).
   - State clearly in the listing: no phone root, internet is used to download the OS image and to load ads.
   - Provide a privacy policy URL mentioning the Yektanet ad (it may collect device/ad data).
4. Ads: Yektanet loads at runtime over the user's own connection; nothing ad-related is bundled. The WebView base URL
   (https://fahim-yaqoobi.ir/) must be the domain registered in the Yektanet panel.
5. Size: the APK contains QEMU libs (tens of MB); the Kali image is downloaded after install, not bundled.
