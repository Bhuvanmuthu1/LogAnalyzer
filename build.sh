#!/usr/bin/env bash
set -euo pipefail

PROJECT_ROOT="$(cd "$(dirname "$0")" && pwd)"
SRC_DIR="$PROJECT_ROOT/src"
CLASSES_DIR="$PROJECT_ROOT/webapp/WEB-INF/classes"
DEFAULT_TOMCAT_HOME="/home/bhuvan/Documents/tomcat/apache-tomcat-10.1.52"
if [ -z "${TOMCAT_HOME:-}" ]; then
  TOMCAT_HOME="$DEFAULT_TOMCAT_HOME"
  echo "Warning: TOMCAT_HOME is not set. Falling back to $DEFAULT_TOMCAT_HOME"
fi

SERVLET_JAR="$TOMCAT_HOME/lib/servlet-api.jar"
JSON_JAR="$TOMCAT_HOME/lib/json-20240303.jar"

rm -rf "$CLASSES_DIR"
mkdir -p "$CLASSES_DIR"

javac -cp "$SERVLET_JAR:$JSON_JAR" -d "$CLASSES_DIR" $(find "$SRC_DIR" -name "*.java")
echo "Compiled classes into $CLASSES_DIR"
