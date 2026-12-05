#!/usr/bin/env bash
set -euo pipefail

find_jdk21() {
  local java version home
  for java in \
    "${JAVA_HOME:-}/bin/java" \
    /usr/lib/jvm/*/bin/java \
    "$HOME"/.sdkman/candidates/java/*/bin/java \
    /opt/*/bin/java \
    /opt/java/*/bin/java; do
    [ -x "$java" ] || continue
    version="$("$java" -version 2>&1 | awk -F '"' '/version/ {print $2; exit}')"
    if [[ "$version" == 21.* ]]; then
      home="$(cd "$(dirname "$java")/.." && pwd)"
      printf '%s\n' "$home"
      return 0
    fi
  done
  return 1
}

JDK21="$(find_jdk21 || true)"

if [ -z "$JDK21" ] && command -v sudo >/dev/null 2>&1 && sudo -n true 2>/dev/null; then
  echo "JDK 21 is not installed; installing openjdk-21-jdk-headless"
  if ! sudo -n apt-get install -y openjdk-21-jdk-headless; then
    sudo -n apt-get update
    sudo -n apt-get install -y openjdk-21-jdk-headless
  fi
  JDK21="$(find_jdk21 || true)"
fi

if [ -z "$JDK21" ]; then
  echo "JDK 21 is not installed; downloading Eclipse Temurin 21"
  archive="/tmp/novelia-jdk21.tar.gz"
  install_dir="$HOME/.cache/novelia-jdk21"
  rm -rf "$install_dir"
  mkdir -p "$install_dir"
  curl --fail --location --retry 3 --connect-timeout 20 --max-time 900 \
    "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse" \
    --output "$archive"
  tar -xzf "$archive" -C "$install_dir" --strip-components=1
  JDK21="$install_dir"
fi

java_version="$("$JDK21/bin/java" -version 2>&1 | awk -F '"' '/version/ {print $2; exit}')"
if [[ "$java_version" != 21.* ]]; then
  echo "JDK 21 is required, found: ${java_version:-unknown}" >&2
  exit 1
fi

{
  echo "JAVA_HOME=$JDK21"
  echo "PATH=$JDK21/bin:$PATH"
} >> "$GITHUB_ENV"
echo "Using JDK 21 at $JDK21"
"$JDK21/bin/java" -version