#!/usr/bin/env bash
# Тесты: по одному кейсу на каждый код ответа 0..8 (+ help). Итого 10 кейсов.
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
APP="$DIR/out/app.jar"

pass=0
total=10

check() {
  local expected="$1"; shift
  local desc="$1"; shift
  java -jar "$APP" "$@" >/dev/null 2>&1
  local actual=$?
  if [ "$actual" -eq "$expected" ]; then
    echo "OK   [$desc] (ожидалось $expected, получено $actual)"
    pass=$((pass+1))
  else
    echo "FAIL [$desc] (ожидалось $expected, получено $actual)"
  fi
}

# 1. Успех: alice читает A.B.C объёмом 10 (права read наследуются от A).
check 0 "успешное выполнение" \
  --login alice --password qwerty --action read --resource A.B.C --volume 10

# 2. Справка.
check 1 "запрошена справка" --help

# 3. Неверный пароль.
check 2 "неверный пароль" \
  --login alice --password wrong --action read --resource A --volume 1

# 4. Неверный логин.
check 3 "неверный логин" \
  --login nobody --password qwerty --action read --resource A --volume 1

# 5. Неизвестное действие.
check 4 "неизвестное действие" \
  --login alice --password qwerty --action fly --resource A --volume 1

# 6. Нет доступа: bob пишет в A.B.C (у bob нет write).
check 5 "нет доступа" \
  --login bob --password 12345 --action write --resource A.B.C --volume 1

# 7. Несуществующий ресурс.
check 6 "несуществующий ресурс" \
  --login alice --password qwerty --action read --resource A.B.X --volume 1

# 8. Некорректный формат ресурса (сегмент с недопустимым символом).
check 7 "некорректный формат ресурса" \
  --login alice --password qwerty --action read --resource "A.B-C" --volume 1

# 9. Превышение максимального объёма: A.B.C max=10, просим 11.
check 8 "превышение объёма" \
  --login alice --password qwerty --action read --resource A.B.C --volume 11

# 10. Успех через execute на A.B (наследование от A + execute на A.B).
check 0 "успешное выполнение (execute)" \
  --login alice --password qwerty --action execute --resource A.B --volume 50

echo "-----"
echo "$pass/$total тестов прошло"