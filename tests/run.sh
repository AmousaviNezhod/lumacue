#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
dest=$(mktemp -d)
trap 'rm -rf "$dest"' EXIT
base=app/src/main/java/studio/lumacue
java com.sun.tools.javac.Main -encoding UTF-8 -d "$dest" "$base/Pavo.java" "$base/Profiles.java" "$base/ControlSession.java" tests/SessionTest.java
java -cp "$dest" studio.lumacue.SessionTest
java com.sun.tools.javac.Main -encoding UTF-8 -cp "$dest" -d "$dest" tests/fakes/android/*/*.java "$base/UartLink.java" tests/GattTest.java
java -cp "$dest" studio.lumacue.GattTest
java com.sun.tools.javac.Main -encoding UTF-8 -cp "$dest" -d "$dest" tests/LiveTest.java
java -cp "$dest" studio.lumacue.LiveTest
