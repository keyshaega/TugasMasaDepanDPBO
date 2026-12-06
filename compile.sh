#!/bin/bash
# Kompilasi: javac menghasilkan file .class ke folder out/
cd "$(dirname "$0")"
mkdir -p out
javac -encoding UTF-8 -d out $(find src -name "*.java") && echo "Kompilasi berhasil."
