# Leafbound Android 0.3.0

This is a modified version of BookOrbit and is not an official BookOrbit release. Modified 18 December 2026.

[![Add to Obtainium](https://img.shields.io/badge/Add_to_Obtainium-6438B5?style=for-the-badge)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://raw.githubusercontent.com/Simoniusss/Leafbound/android-downloads/index.html)

## Set up the native reader

1. Install the [signed Android 8+ build](https://github.com/Simoniusss/Leafbound/releases/tag/leafbound-0.3.0). If upgrading, sign out and disconnect in 0.2.0 first to clear its browsing data. The signed 0.3.0 APK can update 0.2.0 in place.
2. Enter your Leafbound HTTPS origin, for example `https://books.example.org`. Use a system-trusted certificate. A DNS challenge works for private hosts. Self-signed certificates, user-installed roots, URL paths and redirects are refused.
3. Allow public GET requests to `/api/v1/server-identity` through the proxy. The Android app checks the BookOrbit v1 protocol and remembers your instance UUID and account ID. The UUID detects unexpected changes. TLS authenticates the host.
4. Sign in with a local account that has library download permission. Search or browse Library, tap Download, then choose Read in Downloads. The app always opens the saved copy, even with no connection. Tap the page counter to jump. Use Aa to change EPUB text size.
5. For updates, tap Add to Obtainium on the sign-in screen or under Menu. Confirm the HTML source in Obtainium. You can also paste [this feed URL](https://raw.githubusercontent.com/Simoniusss/Leafbound/android-downloads/index.html) there. It points to the latest signed APK. Adding the feed connects Obtainium to GitHub and shares no library address or credentials.

The Material 3 interface uses native Android views throughout. The EPUB reader follows the spine and displays reflowed text from UTF-8 XHTML. It skips images, styles, scripts and embedded media. PDF uses Android PdfRenderer. Files are limited to 256 MiB. EPUB XML is limited to 4 MiB per entry and 16 MiB total. DRM, password-protected PDFs, image-only publications, audio, SSO and library administration need a different reader or the web interface.

## Progress and privacy

- Page turns queue a timestamped update per file. EPUB positions use a percentage, so other readers may resume nearby. PDF also records the page number. Scrolling inside a page is local to that view. Opening a download checks for newer server progress without blocking local reading.
- Android JobScheduler requires a network connection and retries pending changes with backoff, including after a reboot. Android battery limits, a force stop or a disconnected VPN can delay delivery. Menu > Sync progress also checks every download. Keep both clocks accurate. The server decides whether a newer position supersedes an offline edit. Sync uses the Leafbound server, never a direct Kobo connection.
- If the refresh token expires, use Menu > Sign in again with the same account. Pending edits stay on the device. Sync before removing a book. Signing out clears downloads and pending edits even offline. Revoke the session from server settings if the server was unreachable.
- Tokens are encrypted with an Android Keystore AES-GCM key. The app stores book files, titles, progress and the server identity in private Android storage without extra file encryption. Use a locked, encrypted device. Anyone with access to the unlocked app can read its downloads. The app disables backups and standard screenshots, has no analytics SDK and never saves the password. Use only a trusted server and trusted books. Keep Android updated.
- The previous WebView session is separate. If you already upgraded without disconnecting, revoke the old session on your server. To purge residual browsing data, clear Android app storage before downloading books or after syncing them.

## Build and verification

Use Linux with JDK 21, Android SDK Platform 36, Platform Tools and Build Tools 35.0.0. Set ANDROID_HOME and run `./build.sh` here. The wrapper verifies the Gradle distribution checksum. The script runs unit tests and release lint before building the unsigned APK. For a test build use `./gradlew assembleDebug`.

Run `./gradlew connectedDebugAndroidTest` on a connected Android device to exercise native PDF rendering. To check sync end to end, download an EPUB, turn on airplane mode, advance a page, close the app and restore network access. Check the position on the server after Android runs the background job.

To sign your own build, supply LEAFBOUND_KEYSTORE and LEAFBOUND_PASSWORD_FILE as absolute paths outside this repository. Use a PKCS12 keystore with alias `leafbound` and the same password for key and store. Keep the key and password separate, private and backed up. A different signing key cannot update an existing installation.

Verify a downloaded APK in the same folder as its checksum.

```sh
sha256sum -c Leafbound-0.3.0.apk.sha256
"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --verbose --print-certs Leafbound-0.3.0.apk
```

The SHA-256 digest of the 0.3.0 signing certificate is `61719d0e4a4b89f6498e20e3b5bc9ae02eef1a60f50687cd36278557793ebae9`.

[Powered by BookOrbit](https://github.com/bookorbit/bookorbit). See the [license](../../LICENSE), [additional terms](../../ADDITIONAL_TERMS.md) and [notices](../../NOTICE).
