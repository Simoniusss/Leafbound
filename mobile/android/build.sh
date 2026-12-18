#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
tools=${BUILD_TOOLS:-"$ANDROID_HOME/build-tools/35.0.1"}
jar=${ANDROID_JAR:-"$ANDROID_HOME/platforms/android-35/android.jar"}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/res/drawable-nodpi" "$work/classes"
cp ../../client/public/pwa-192x192.png "$work/res/drawable-nodpi/leafbound.png"
"$tools/aapt" package -M AndroidManifest.xml -S "$work/res" -I "$jar" -F "$work/base.apk"
javac --release 8 -classpath "$jar" -d "$work/classes" LibraryActivity.java
"$tools/d8" --min-api 26 --lib "$jar" --output "$work" "$work"/classes/io/github/simoniusss/leafbound/*.class
(cd "$work" && zip -q base.apk classes.dex)
"$tools/zipalign" -f 4 "$work/base.apk" "$work/aligned.apk"
key="$HOME/.android/leafbound-debug.jks"
if [[ ! -f "$key" ]]; then
    mkdir -p "$HOME/.android"
    keytool -genkeypair -keystore "$key" -storepass android -keypass android -alias debug -keyalg RSA -validity 3650 -dname "CN=Leafbound Debug"
fi
"$tools/apksigner" sign --ks "$key" --ks-pass pass:android --out Leafbound-debug.apk "$work/aligned.apk"
"$tools/apksigner" verify --verbose Leafbound-debug.apk
