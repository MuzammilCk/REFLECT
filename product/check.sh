#!/bin/bash
# Run from any directory with JDK 17, SDK 35 and the cached Gradle dependencies.
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew -p product --offline --max-workers=2 :launcher:assembleDebug :launcher:assembleDebugAndroidTest :launcher:compileDebugUnitTestKotlin :launcher:lintDebug
classes=product/launcher/build/tmp/kotlin-classes
cache="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
stdlib=$(find "$cache/org.jetbrains.kotlin/kotlin-stdlib/2.0.21" -name 'kotlin-stdlib-2.0.21.jar' -print -quit)
apk=product/launcher/build/outputs/apk/debug/launcher-debug.apk
"$JAVA_HOME/bin/java" -cp "$classes/debug:$classes/debugUnitTest:$stdlib" com.reflect.home.ProductChecksKt
host=product/launcher/build/host
mkdir -p "$host"
"$JAVA_HOME/bin/javac" -cp "$classes/debug:$stdlib" -d "$host" $(find product/launcher/src/test/host -name '*.java')
"$JAVA_HOME/bin/java" -cp "$host:$classes/debug:$stdlib" StoreChecks
buildTools="$ANDROID_HOME/build-tools/34.0.0"
"$buildTools/apksigner" verify --verbose "$apk"
"$buildTools/aapt2" dump badging "$apk" | grep -E '^(package:|sdkVersion:|targetSdkVersion:|launchable-activity:)'
"$buildTools/aapt2" dump badging "$apk" | grep -q "^package: name='com.reflect.home' versionCode='5' versionName='005'"
permissions=$("$buildTools/aapt2" dump permissions "$apk")
if grep -q 'uses-permission' <<<"$permissions"; then
    echo "Unexpected permission" >&2
    exit 1
fi
# Check the compiled receiver and policy in the actual APK.
manifest=$("$buildTools/aapt2" dump xmltree "$apk" --file AndroidManifest.xml)
grep -q 'com.reflect.home.LockAdmin' <<<"$manifest"
grep -q 'android.permission.BIND_DEVICE_ADMIN' <<<"$manifest"
grep -q 'android.app.device_admin' <<<"$manifest"
policy=$("$buildTools/aapt2" dump xmltree "$apk" --file res/xml/lock_policy.xml)
[[ $(awk '$1=="E:" { print $2 }' <<<"$policy") = $'device-admin\nuses-policies\nforce-lock' ]]
echo 'PASS · compiled lock-only device policy'
sha256sum "$apk"
fixture=product/launcher/build/outputs/apk/androidTest/debug/launcher-debug-androidTest.apk
"$buildTools/apksigner" verify "$fixture"
"$buildTools/aapt2" dump xmltree "$fixture" --file AndroidManifest.xml | grep -E 'instrumentation|targetPackage|ArcChecks'
sha256sum "$fixture"
