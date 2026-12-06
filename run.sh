#!/bin/bash
# Jalankan dari root project agar folder assets/ ditemukan. Semua jar di lib/ ikut dipakai.
cd "$(dirname "$0")"
[ -d out ] || ./compile.sh
java -cp "out:lib/*" ecowarrior.Main
