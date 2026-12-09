#!/usr/bin/env bash
# Builds and runs Elemental Surge without Maven: fetches the LWJGL/JOML jars once, compiles engine + game with javac.
set -euo pipefail

cd "$(dirname "$0")"
LIB=lib
OUT=target/surge
LWJGL=3.3.6
JOML=1.10.8
MAVEN=https://repo1.maven.org/maven2

case "$(uname -s)-$(uname -m)" in
  Darwin-arm64)  NATIVES=natives-macos-arm64 ;;
  Darwin-*)      NATIVES=natives-macos ;;
  Linux-aarch64) NATIVES=natives-linux-arm64 ;;
  Linux-*)       NATIVES=natives-linux ;;
  *) echo "Unsupported platform: $(uname -s)-$(uname -m)" >&2; exit 1 ;;
esac

if [[ -z "${JAVA_HOME:-}" && "$(uname -s)" == Darwin ]]; then
  JAVA_HOME=$(/usr/libexec/java_home -v 21+ 2>/dev/null || true)
fi
JAVA_BIN=${JAVA_HOME:+$JAVA_HOME/bin/}
if ! "${JAVA_BIN}javac" -version 2>&1 | grep -qE 'javac (2[1-9]|[3-9][0-9])'; then
  echo "JDK 21 or newer is required (the engine uses Java 21 APIs). Set JAVA_HOME." >&2
  exit 1
fi

mkdir -p "$LIB"
fetch() {
  [[ -f "$LIB/$(basename "$1")" ]] || curl -sfL -o "$LIB/$(basename "$1")" "$MAVEN/$1"
}
for module in lwjgl lwjgl-glfw lwjgl-opengl lwjgl-stb; do
  fetch "org/lwjgl/$module/$LWJGL/$module-$LWJGL.jar"
  fetch "org/lwjgl/$module/$LWJGL/$module-$LWJGL-$NATIVES.jar"
done
fetch "org/joml/joml/$JOML/joml-$JOML.jar"

CP=$(find "$LIB" -name '*.jar' | sort | tr '\n' ':')
rm -rf "$OUT" && mkdir -p "$OUT"
"${JAVA_BIN}javac" -d "$OUT" -cp "$CP" \
  $(find src/main/java -name '*.java') $(find src/test/java/Surge -name '*.java')

JVM_FLAGS=(--enable-native-access=ALL-UNNAMED)
[[ "$(uname -s)" == Darwin ]] && JVM_FLAGS+=(-XstartOnFirstThread)
exec "${JAVA_BIN}java" "${JVM_FLAGS[@]}" -cp "$OUT:$CP" Surge.ElementalSurge "$@"
