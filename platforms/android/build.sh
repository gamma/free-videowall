#!/usr/bin/env bash
# Build a local sideload preview using JDK 17 and Android SDK 35.
set -euo pipefail
cd "$(dirname "$0")/../.."
src=platforms/android
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-"$HOME/Library/Android/sdk"}}
tools=${BUILD_TOOLS:-"$sdk/build-tools/35.0.0"}
api=${ANDROID_JAR:-"$sdk/platforms/android-35/android.jar"}
aapt=${AAPT2:-"$tools/aapt2"}
d8=${D8:-"$tools/d8"}
build=$(mktemp -d)
trap 'rm -rf "$build"' EXIT
package=de.gammaproduction.freevideowall
manifest="$src/AndroidManifest.xml"
key="$HOME/.android/debug.keystore"
apk="$PWD/dist/free-videowall-android.apk"
case "${1:-}" in
    --ci)
        # Keep disposable test signatures separate from existing sideload installations.
        package="$package.ci"
        key="$build/ci.keystore"
        apk="$PWD/dist/free-videowall-android-ci.apk"
        sed 's/android:label="Free Videowall"/android:label="Free Videowall CI"/' \
            "$manifest" > "$build/AndroidManifest.xml"
        manifest="$build/AndroidManifest.xml"
        ;;
    "") ;;
    *) echo "Usage: $0 [--ci]" >&2; exit 2 ;;
esac
mkdir -p dist "$build"/{classes,res/drawable-nodpi}
cp -R "$src/res/"* "$build/res/"
cp website/assets/icon.png "$build/res/drawable-nodpi/icon.png"
cp images/branding/splash-hd.jpg "$build/res/drawable-nodpi/banner.jpg"
"$aapt" compile --dir "$build/res" -o "$build/res.zip"
"$aapt" link -I "$api" --manifest "$manifest" --rename-manifest-package "$package" \
    --java "$build" -o "$build/app.apk" "$build/res.zip"
javac -encoding UTF-8 --release 8 -classpath "$api" -d "$build/classes" "$src"/src/*.java "$build"/de/gammaproduction/freevideowall/R.java
javac --release 8 -encoding UTF-8 -cp "$build/classes" -d "$build/tests" "$src"/tests/*.java
java -ea -cp "$build/classes:$build/tests" de.gammaproduction.freevideowall.PlaylistTest examples/playlist.m3u
java -ea -cp "$build/classes:$build/tests" de.gammaproduction.freevideowall.DissolveTest
jar cf "$build/classes.jar" -C "$build/classes" .
"$d8" --min-api 24 --lib "$api" --output "$build" "$build/classes.jar"
(cd "$build" && zip -q app.apk classes.dex)
if [[ -n ${APK_SIGNER:-} ]]; then
    "$APK_SIGNER" "$build/app.apk" "$apk"
else
    if [[ ! -f "$key" ]]; then
        mkdir -p "$(dirname "$key")"
        (umask 077; keytool -genkeypair -keystore "$key" -storepass android -keypass android -alias androiddebugkey \
            -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Android Debug,O=Android,C=US')
    fi
    "$tools/zipalign" 4 "$build/app.apk" "$build/aligned.apk"
    "$tools/apksigner" sign --ks "$key" --ks-pass pass:android --ks-key-alias androiddebugkey --out "$apk" "$build/aligned.apk"
    "$tools/zipalign" -c 4 "$apk"
    "$tools/apksigner" verify --verbose "$apk"
fi
"$aapt" dump badging "$apk" > "$build/badging"
grep -F "package: name='$package'" "$build/badging"
for kind in launchable-activity leanback-launchable-activity; do
    grep -E "^$kind: name='de[.]gammaproduction[.]freevideowall[.]Player'" "$build/badging"
done
"$aapt" dump permissions "$apk" > "$build/permissions"
if grep -q 'android.permission.INTERNET' "$build/permissions"; then
    echo "Unexpected network permission in offline player" >&2
    exit 1
fi
echo "$apk"
