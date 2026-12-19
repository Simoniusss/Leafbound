# Leafbound

A self-hosted library for ebooks, comics, PDFs and audiobooks. Leafbound pairs a quieter reading dashboard with a phone navigation bar and a small open-source Android client. No app subscription is required.

This is a modified version of BookOrbit and is not an official BookOrbit release. Modified 18 December 2026.

<img src="docs/images/leafbound.webp" width="800" alt="Leafbound sign-in screen with a forest and lake illustration">

## Run your own server

Install Docker with Compose. For a fresh install, run the following in a terminal.

```sh
git clone --branch leafbound-0.3.0 https://github.com/Simoniusss/Leafbound.git
cd Leafbound
mkdir -p books data/app data/postgres
cp .env.example .env
docker build -t leafbound:0.3.0 .
```

Set APP_URL in .env to the HTTPS origin you will open on your phone. Set POSTGRES_PASSWORD and JWT_SECRET to separate values generated with `openssl rand -hex 32`. Generate SETUP_BOOTSTRAP_TOKEN with `openssl rand -hex 16`. Keep APP_IMAGE set to leafbound:0.3.0. Point BOOKS_HOST_PATH to your books and check the PUID and PGID permissions.

Start with `docker compose up -d`. Put a reverse proxy with a trusted TLS certificate in front of port 3000. Open the site and use your bootstrap token to create the first account. These instructions assume a fresh installation. Back up any existing library and database before migrating, as the Compose service and volume names are shared with upstream.

## On a phone

[Download the signed Android APK and checksum](https://github.com/Simoniusss/Leafbound/releases/tag/leafbound-0.3.0)

[![Add to Obtainium](https://img.shields.io/badge/Add_to_Obtainium-6438B5?style=for-the-badge)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://raw.githubusercontent.com/Simoniusss/Leafbound/android-downloads/index.html)

- **Android 8+**. The native Material 3 app downloads DRM-free EPUB text and PDF files. Open Downloads to read offline. Page changes sync to your server automatically when Android allows network access.
- **Connecting**. Enter the origin of your trusted server, such as `https://books.example.org` or `https://books.example.org:8443`. Use a valid system-trusted certificate whose name matches your server and a local account. Do not forward the server directly to the internet if you only need LAN or VPN access. See the [security and build guide](mobile/android/README.md).
- **Kobo and KOReader**. Configure your device on the server under reader settings. Devices sync with the same server independently of the phone. Keep device tokens private and use HTTPS. The Android app does not pair directly with a Kobo.
- **iPhone and iPad**. Open your server in Safari, tap Share, choose Add to Home Screen and enable Open as Web App if offered. Android users can also install the web app from Chrome.

Sign out and disconnect in 0.2.0 before upgrading to clear old browsing data. The signed update preserves the Android package identity. Sign in again to start a native session. Keep using the browser for SSO, uploads, illustrated or fixed-layout EPUBs, comics and audio.

## Source and credits

[Powered by BookOrbit](https://github.com/bookorbit/bookorbit)

Copyright (C) 2025-2026 neon. Additional copyright is held by the respective BookOrbit contributors.

Licensed under the GNU Affero General Public License, version 3 only, with additional terms. This software is provided without warranty. You may redistribute and modify it under those terms.

See [LICENSE](LICENSE), [additional terms](ADDITIONAL_TERMS.md), [NOTICE](NOTICE) and the [original project documentation](UPSTREAM.md). The upstream store links and Docker images belong to the original project. For a modified deployment, update the source links in both legal notices to the exact source you host.
