#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
sdk=${ANDROID_HOME:-$HOME/android}
out="$PWD/build/robolectric"
mkdir -p "$out/com/android/tools"
if [[ -z ${TEST_CP:-} ]]; then
    mvn -B -f tests/jvm/pom.xml org.apache.maven.plugins:maven-dependency-plugin:3.8.1:build-classpath -Dmdep.outputFile="$out/cp"
    TEST_CP=$(cat "$out/cp")
fi
cp="$out:$sdk/platforms/android-35/android.jar:$TEST_CP"
IFS=: read -ra deps <<< "$TEST_CP"
for file in "${deps[@]}"; do
    if [[ "$file" == *.aar ]]; then
        jar="$out/$(basename "$file").jar"
        unzip -p "$file" classes.jar > "$jar"
        cp="$cp:$jar"
    fi
done
echo "android_resource_apk=$PWD/build/three-locations.apk" > "$out/com/android/tools/test_config.properties"
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -proc:none -d "$out" -cp "$cp" build/R.java src/*.java tests/jvm/ActivityTest.java
java -XX:TieredStopAtLevel=1 -cp "$cp" -Drobolectric.dependency.repo.url=https://repo.maven.apache.org/maven2 "$@" org.junit.runner.JUnitCore app.threelocations.ActivityTest
