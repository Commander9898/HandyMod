#!/bin/sh
# HandyMod-Relay unter Linux/macOS starten (Java 21 oder neuer).
cd "$(dirname "$0")" || exit 1
JAR=$(ls handymod-relay-*.jar 2>/dev/null | sort -V | tail -1)
[ -z "$JAR" ] && { echo "handymod-relay-*.jar nicht gefunden"; exit 1; }
exec java -Xmx256m -jar "$JAR" --port 25580 --daten relay-daten
