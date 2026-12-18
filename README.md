# Leafbound

A self-hosted library for ebooks, comics, PDFs and audiobooks. Leafbound pairs a quieter reading dashboard with a phone navigation bar and a small open-source Android client. No app subscription is required.

This is a modified version of BookOrbit and is not an official BookOrbit release. Modified 18 December 2026.

<img src="docs/images/leafbound.webp" width="800" alt="Leafbound sign-in screen with a forest and lake illustration">

## Run your own server

Install Docker with Compose. For a fresh install, run the following in a terminal.

```sh
git clone --branch leafbound-0.1.0 https://github.com/Simoniusss/Leafbound.git
cd Leafbound
mkdir -p books data/app data/postgres
cp .env.example .env
docker build -t leafbound:0.1.0 .
```

Set APP_URL in .env to the HTTPS origin you will open on your phone. Set POSTGRES_PASSWORD and JWT_SECRET to separate values generated with `openssl rand -hex 32`. Generate SETUP_BOOTSTRAP_TOKEN with `openssl rand -hex 16`. Keep APP_IMAGE set to leafbound:0.1.0. Point BOOKS_HOST_PATH to your books and check the PUID and PGID permissions.

Start with `docker compose up -d`. Put a reverse proxy with a trusted TLS certificate in front of port 3000. Open the site and use your bootstrap token to create the first account. These instructions assume a fresh installation. Back up any existing library and database before migrating, as the Compose service and volume names are shared with upstream.

## On a phone

- **Android 8 or later**. Build the [Android app](mobile/android) on Linux with JDK 21, zip, Android SDK Platform 35 and Build Tools 35.0.1. Set ANDROID_HOME to the SDK directory and run `./mobile/android/build.sh`. Install the resulting Leafbound-debug.apk for testing. The script creates a local debug key. Use your own release signing key for distribution.
- **Connecting**. Enter the HTTPS origin of a trusted Leafbound server without a subpath. The native launcher remembers the address. Sign in with a local account. The server bar returns to the launcher. Android Back navigates the reader history. Sign out in the reader before sharing your device. Returning to the launcher keeps your session.
- **iPhone and iPad**. Open your server in Safari, tap Share, choose Add to Home Screen and enable Open as Web App if offered. Android users can also install the web app from Chrome.

The Android app runs the server's reader in Android System WebView. Keep WebView current. Use the browser for external identity providers, file uploads and exports. Native offline downloads and background playback controls are outside this first version. A working server is required.

## Source and credits

[Powered by BookOrbit](https://github.com/bookorbit/bookorbit)

Copyright (C) 2025-2026 neon. Additional copyright is held by the respective BookOrbit contributors.

Licensed under the GNU Affero General Public License, version 3 only, with additional terms. This software is provided without warranty. You may redistribute and modify it under those terms.

See [LICENSE](LICENSE), [additional terms](ADDITIONAL_TERMS.md), [NOTICE](NOTICE) and the [original project documentation](UPSTREAM.md). The upstream store links and Docker images belong to the original project. For a modified deployment, update the source links in both legal notices to the exact source you host.
