#!/usr/bin/env sh
set -e

DIR="$(cd "$(dirname "$0")" && pwd)"

if [ -z "$JAVA_HOME" ]; then
  JAVA_BIN="java"
else
  JAVA_BIN="$JAVA_HOME/bin/java"
fi

exec "$JAVA_BIN" -jar "$DIR/gradle/wrapper/gradle-wrapper.jar" "$@"

