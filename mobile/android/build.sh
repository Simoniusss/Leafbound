#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME to the SDK root}"
./gradlew testReleaseUnitTest lintRelease assembleRelease

if [[ -z "${LEAFBOUND_KEYSTORE:-}" ]]; then
    echo "Unsigned APK in build/outputs/apk/release/"
    exit 0
fi
: "${LEAFBOUND_PASSWORD_FILE:?Supply the path to the keystore password file}"
signer="$ANDROID_HOME/build-tools/35.0.0/apksigner"
apk=Leafbound-0.2.0.apk
"$signer" sign --ks "$LEAFBOUND_KEYSTORE" --ks-pass "file:$LEAFBOUND_PASSWORD_FILE" \
    --ks-key-alias leafbound --v4-signing-enabled false --out "$apk" \
    build/outputs/apk/release/Leafbound-release-unsigned.apk
"$signer" verify --verbose --print-certs "$apk"
sha256sum "$apk" > "$apk.sha256"
