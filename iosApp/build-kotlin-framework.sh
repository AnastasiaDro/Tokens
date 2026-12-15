#!/bin/sh
set -eu

case "${CONFIGURATION:-}:${PLATFORM_NAME:-}" in
    Debug:iphoneos) framework_task=:shared:linkDebugFrameworkIosArm64 ;;
    Debug:iphonesimulator) framework_task=:shared:linkDebugFrameworkIosSimulatorArm64 ;;
    Release:iphoneos) framework_task=:shared:linkReleaseFrameworkIosArm64 ;;
    Release:iphonesimulator) framework_task=:shared:linkReleaseFrameworkIosSimulatorArm64 ;;
    *)
        printf 'error: Unsupported Kotlin framework configuration: CONFIGURATION=%s PLATFORM_NAME=%s\n' \
            "${CONFIGURATION:-<unset>}" "${PLATFORM_NAME:-<unset>}" >&2
        exit 1
        ;;
esac

cd "$SRCROOT/.."
printf 'Building TokensShared for %s / %s with %s\n' "$CONFIGURATION" "$PLATFORM_NAME" "$framework_task"
set -- "$framework_task" :shared:syncComposeResourcesForIos
if [ "$CONFIGURATION" = Release ]; then
    # Kotlin/Native optimization exceeds the project's default Gradle heap.
    set -- "-Dorg.gradle.jvmargs=${KOTLIN_RELEASE_GRADLE_JVM_ARGS:--Xmx6g -Dfile.encoding=UTF-8}" "$@"
fi
exec ./gradlew "$@"
