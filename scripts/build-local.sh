#!/usr/bin/env bash
# Standalone Android SDK build for this prototype. The key is local, for testing only.
set -euo pipefail
cd "$(dirname "$0")/.."
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
bt="$sdk/build-tools/35.0.0"
lib="$sdk/platforms/android-35/android.jar"
if [[ ! -x "$bt/aapt2" || ! -f "$lib" ]]; then
  echo "Set ANDROID_HOME and install Android Platform 35 and Build Tools 35.0.0." >&2
  exit 1
fi
root="$PWD"
src=app/src/main
mkdir -p build
work=$(mktemp -d "$root/build/stage.XXXXXXXX")
trap 'rm -rf "$work"' EXIT
mkdir -p "$work"/{classes,dex,src}
"$bt/aapt2" compile --dir "$src/res" -o "$work/res.zip"
sed 's/<manifest /<manifest package="studio.lumacue" android:versionCode="2" android:versionName="0.2.0" /' "$src/AndroidManifest.xml" >"$work/AndroidManifest.xml"
"$bt/aapt2" link -I "$lib" --manifest "$work/AndroidManifest.xml" -o "$work/base.apk" --min-sdk-version 26 --target-sdk-version 35 --java "$work/src" "$work/res.zip"
java com.sun.tools.javac.Main -encoding UTF-8 -source 8 -target 8 -Xlint:-options -bootclasspath "$lib:$bt/core-lambda-stubs.jar" -d "$work/classes" "$src"/java/studio/lumacue/*.java "$work"/src/studio/lumacue/R.java
"$bt/d8" --min-api 26 --lib "$lib" --output "$work/dex" "$work"/classes/studio/lumacue/*.class
(cd "$work/dex"; zip -q -0 ../base.apk classes*.dex)
"$bt/zipalign" -f -p 4 "$work/base.apk" "$work/aligned.apk"
key=build/local-test.jks
if [[ ! -f "$key" ]]; then
  keytool -genkeypair -keystore "$key" -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=LumaCue Local Test,O=LumaCue,C=XX"
fi
"$bt/apksigner" sign --ks "$key" --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --v4-signing-enabled false --out build/LumaCue.apk "$work/aligned.apk"
"$bt/apksigner" verify --verbose build/LumaCue.apk
"$bt/zipalign" -c -p 4 build/LumaCue.apk
echo "APK saved in build/LumaCue.apk"
