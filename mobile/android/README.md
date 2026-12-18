# Leafbound Android 0.2.0

This is a modified version of BookOrbit and is not an official BookOrbit release. Modified 18 December 2026.

The launcher, dialogs and connection controls use Material Components for Android with Material 3 light and dark themes. Android System WebView displays the reader delivered by your Leafbound server. Install the matching server version for the Android content security policy and mobile controls.

## Before signing in

1. Only enter an HTTPS origin you control or trust. Use DNS and a certificate issued by a system-trusted CA, including for a private server. A DNS challenge can issue a certificate without exposing the server publicly. HTTP, user-installed roots, self-signed certificates, paths and credentials in the address are refused.
2. Allow unauthenticated GET requests to `/api/v1/server-identity` through your reverse proxy. It must return HTTP 200 without redirects. The compatibility check expects product `bookorbit`, protocol 1 and an instance UUID. An instance UUID is public. It helps detect accidental server replacement and is not proof of ownership. Android validates the TLS certificate.
3. Opt into remembering the origin and instance ID only on a trusted device. They are stored in the app’s private preferences, without additional encryption. Uncheck the box to forget them. Investigate an unexpected identity change before clearing this setting.
4. Sign in with a local Leafbound account. Use the browser for external identity providers, uploads, downloads and links to external services. Some features that use third-party content directly, including online dictionaries and translation, are restricted.

## Session privacy

- WebView stores a session locally while it runs. The app disables backups, screenshots through standard Android capture, WebView debugging, third-party cookies, mixed content, local file access, background service-worker networking and web geolocation. It exposes no JavaScript bridge. It adds no analytics SDK.
- Disconnect requests deletion of cookies, cache and website storage. The next launch also waits for deletion before allowing a connection. After five minutes away the app clears data when you return. A process killed by the OS can leave data on disk until the next launch. Sync before disconnecting. Offline changes can be lost.
- Disconnect does not revoke a server token. Sign out in the library first or revoke the session in account settings. Keep the device locked, updated and encrypted.
- A trusted server is essential. It supplies executable web content, receives account activity and may contact external services through configured integrations. WebView request filtering does not see every redirect or WebSocket. The matching web client adds a same-origin content policy. Neither control can protect you from a malicious server, compromised OS or keyboard.
- Report security concerns privately to the operator. Do not post passwords, session IDs, Kobo sync URLs, logs with credentials or personal library data in issues.

## Build and verification

Use Linux with JDK 21, Android SDK Platform 36, Platform Tools and Build Tools 35.0.0. Set ANDROID_HOME and run `./build.sh` here. The wrapper verifies the Gradle distribution checksum. The script runs unit tests and release lint before building the unsigned APK. For a test build use `./gradlew assembleDebug`.

To sign your own build, supply LEAFBOUND_KEYSTORE and LEAFBOUND_PASSWORD_FILE as absolute paths outside this repository. Use a PKCS12 keystore with alias `leafbound` and the same password for key and store. Keep the key and password separate, private and backed up. A different signing key cannot update an existing installation.

Verify a downloaded APK in the same folder as its checksum.

```sh
sha256sum -c Leafbound-0.2.0.apk.sha256
"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --verbose --print-certs Leafbound-0.2.0.apk
```

The SHA-256 digest of the 0.2.0 signing certificate is `61719d0e4a4b89f6498e20e3b5bc9ae02eef1a60f50687cd36278557793ebae9`.

[Powered by BookOrbit](https://github.com/bookorbit/bookorbit). See the [license](../../LICENSE), [additional terms](../../ADDITIONAL_TERMS.md) and [notices](../../NOTICE).
