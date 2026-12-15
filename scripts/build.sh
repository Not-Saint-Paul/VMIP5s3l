#!/usr/bin/env bash
set -e

# Каталог, в котором лежит скрипт.
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$DIR"

# Пути к библиотеке kotlinx-cli (укажите свои, если нужно).
KOTLINX_CLI_JAR="${KOTLINX_CLI_JAR:-libs/kotlinx-cli-jvm-0.3.6.jar}"
KOTLIN_STDLIB_JAR="${KOTLIN_STDLIB_JAR:-$KOTLIN_HOME/lib/kotlin-stdlib.jar}"

if [ ! -f "$KOTLINX_CLI_JAR" ]; then
  echo "Не найден kotlinx-cli jar: $KOTLINX_CLI_JAR" >&2
  echo "Скачайте kotlinx-cli-jvm-0.3.6.jar и положите в libs/ или задайте KOTLINX_CLI_JAR" >&2
  exit 1
fi

mkdir -p out

echo "Компиляция..."
kotlinc src -include-runtime -d out/app.jar -cp "$KOTLINX_CLI_JAR"

# Добавляем kotlinx-cli в манифест classpath нельзя — проще скопировать его рядом
# и запускать с -cp. Но так как нужен java -jar app.jar, распакуем зависимость.
mkdir -p out/extract
cd out/extract
jar xf "../../$KOTLINX_CLI_JAR"
cd ../..

# Объединяем: распакованные классы kotlinx-cli + наш app.jar
jar uf out/app.jar -C out/extract .

echo "Готово: out/app.jar"