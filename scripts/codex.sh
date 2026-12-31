#!/bin/sh
# Shared by Codex worktrees, cloud setup, contributors and Android CI.
set -eu
cd "$(dirname "$0")/.."

die() {
    echo "$*" >&2
    exit 1
}

mode=${1:-setup}
case "$mode" in
    setup|prepare|check|offline) ;;
    *) die "Usage: sh scripts/codex.sh [setup|prepare|check|offline]" ;;
esac
[ "$#" -le 1 ] || die "Expected one mode at most."

if [ -n "${JAVA_HOME:-}" ]; then
    [ -x "$JAVA_HOME/bin/java" ] || die "Check JAVA_HOME. It must point at a JDK."
    export PATH="$JAVA_HOME/bin:$PATH"
fi
command -v java >/dev/null || die "Install JDK 17 and set JAVA_HOME."
java --list-modules | grep -q '^jdk.compiler@' || die "A JDK with the Java compiler is required."
java -version
sh tests/run.sh

sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
if [ -z "$sdk" ]; then
    for candidate in "$HOME/Android/Sdk" "$HOME/Library/Android/sdk" /opt/android-sdk /usr/local/lib/android/sdk; do
        if [ -d "$candidate" ]; then
            sdk=$candidate
            break
        fi
    done
fi
sdk_ready() {
    [ -n "$sdk" ] && [ -f "$sdk/platforms/android-35/android.jar" ] &&
        [ -x "$sdk/build-tools/34.0.0/aapt2" ]
}

if [ "$mode" = setup ]; then
    if sdk_ready; then
        echo "Android SDK packages detected. Run sh scripts/codex.sh check for a full build."
    else
        echo "Core tests only. For Android setup see docs/DEVELOPMENT.md."
    fi
    exit 0
fi

if [ "$mode" = prepare ] && ! sdk_ready; then
    [ -n "$sdk" ] || die "Set ANDROID_HOME to a writable Android SDK. See docs/DEVELOPMENT.md."
    manager="$sdk/cmdline-tools/latest/bin/sdkmanager"
    if [ ! -x "$manager" ]; then
        manager=$(command -v sdkmanager) || die "Install Android command-line tools first."
    fi
    # Provision only on explicit request. Leave SDK license decisions to the operator.
    "$manager" --sdk_root="$sdk" "platforms;android-35" "build-tools;34.0.0" </dev/null
fi
sdk_ready || die "Missing platform 35 or Build Tools 34.0.0. Check ANDROID_HOME and docs/DEVELOPMENT.md."
export ANDROID_HOME="$sdk"
set -- --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
if [ "$mode" = offline ]; then
    set -- --offline "$@"
fi
./gradlew "$@"
apk=app/build/outputs/apk/debug/app-debug.apk
[ -s "$apk" ] || die "Missing debug APK at $apk"
echo "Debug APK ready at $apk"
