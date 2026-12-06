#!/usr/bin/env bash
set -euo pipefail

chmod +x gradlew

./gradlew \
  -Dorg.gradle.jvmargs="-Xmx5g -XX:MaxMetaspaceSize=1g -Dfile.encoding=UTF-8" \
  --max-workers=2 \
  test \
  :app:compileAppDebugAndroidTestKotlin \
  :app:assembleAppDebug \
  :verifyOxygenXSnapshot \
  --no-daemon \
  --no-configuration-cache
