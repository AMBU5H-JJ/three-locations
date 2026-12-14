#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:-$HOME/android}
export PATH="$sdk/build-tools/35.0.0:$PATH"
platform="$sdk/platforms/android-35/android.jar"
mkdir -p build
work=$(mktemp -d "$PWD/build/tmp.XXXXXXXX")
trap 'rm -rf "$work"' EXIT
compile() {
    java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options "$@"
}
compile -d "$work/test" src/Counter.java tests/CounterTest.java
java -cp "$work/test" app.threelocations.demo.CounterTest
compile -classpath "$platform" -d "$work/classes" src/*.java
d8 --min-api 26 --lib "$platform" --output "$work" "$work"/classes/app/threelocations/demo/*.class
aapt2 link -I "$platform" --manifest AndroidManifest.xml -o "$work/app.apk"
(cd "$work" && zip -q app.apk classes.dex && zipalign -f 4 app.apk aligned.apk)
key="$PWD/build/debug.keystore"
if [[ ! -f "$key" ]]; then
    keytool -genkeypair -keystore "$key" -storepass android -keypass android -alias debug \
        -keyalg RSA -validity 3650 -dname "CN=Android Debug"
fi
apksigner sign --ks "$key" --ks-pass pass:android --out "$work/demo.apk" "$work/aligned.apk"
apksigner verify --verbose "$work/demo.apk"
mv "$work/demo.apk" build/demo.apk
