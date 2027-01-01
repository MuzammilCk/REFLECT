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
# Only Android may bind this opt-in service. Reject event subscriptions, flags
# and extra capabilities, including future attributes not on this allowlist.
[[ $(grep -c 'E: service ' <<<"$manifest") == 1 ]]
service=$(sed -n '/E: service /,/^          E: /p' <<<"$manifest")
for value in com.reflect.home.AccessibilityLock android.permission.BIND_ACCESSIBILITY_SERVICE \
    android.accessibilityservice.AccessibilityService android.accessibilityservice; do
    grep -Fq "=\"$value\"" <<<"$service"
done
grep -Eq ':exported\(.*\)=true' <<<"$service"
lockId=$("$buildTools/aapt2" dump resources "$apk" | awk '$3=="xml/accessibility_lock" {print $2}')
[[ -n $lockId ]]
grep -Fq "=@$lockId" <<<"$service"
config=$("$buildTools/aapt2" dump xmltree "$apk" --file res/xml/accessibility_lock.xml)
[[ $(awk '$1=="E:" {print $2}' <<<"$config") == accessibility-service ]]
[[ $(grep -c 'A: ' <<<"$config") == 8 ]]
grep -Eq ':description\(.*\)=@' <<<"$config"
for capability in RetrieveWindowContent RequestTouchExplorationMode RequestFilterKeyEvents \
    ControlMagnification PerformGestures RequestFingerprintGestures TakeScreenshot; do
    grep -Eq ":can$capability\\(.*\\)=false$" <<<"$config"
done
echo 'PASS · system-bound lock service, no subscribed events, flags or capabilities'
sha256sum "$apk"
fixture=product/launcher/build/outputs/apk/androidTest/debug/launcher-debug-androidTest.apk
"$buildTools/apksigner" verify "$fixture"
"$buildTools/aapt2" dump xmltree "$fixture" --file AndroidManifest.xml | grep -E 'instrumentation|targetPackage|ArcChecks'
sha256sum "$fixture"
