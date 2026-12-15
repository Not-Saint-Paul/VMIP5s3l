#!/usr/bin/env bash
# Запуск приложения с передачей всех аргументов.
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
java -jar "$DIR/out/app.jar" "$@"