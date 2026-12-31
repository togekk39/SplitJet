#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
dest=$(mktemp -d)
trap 'rm -rf "$dest"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -d "$dest" app/src/main/java/io/github/togekk39/splitjet/Transfer.java tests/TransferTest.java
java -cp "$dest" io.github.togekk39.splitjet.TransferTest
