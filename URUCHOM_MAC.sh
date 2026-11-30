#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
JAR='target/kompilator-c-evm-1.0.0.jar'
if [[ ! -f "$JAR" ]]; then
  echo 'Brak pliku JAR. Najpierw wykonaj: mvn clean package'
  exit 1
fi
for sample in 01_arytmetyka 03_petla 04_funkcje; do
  echo "=== DEMO: $sample ==="
  java -jar "$JAR" "examples/$sample.c" --run
done
