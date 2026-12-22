#!/bin/bash
# Проверка собранного образа: запускает контейнеры с аргументами приложения и сравнивает
# коды завершения с ожидаемыми (ненулевые ожидаемые коды тоже считаются успехом проверки).
#   bash scripts/docker-test.sh <имя:тег>
# Код возврата скрипта не нулевой, если хотя бы одна проверка не совпала.
cd "$(dirname "$0")/.." || exit 1

IMAGE="${1:?Использование: docker-test.sh <имя:тег>}"

pass=0
total=0
LAST_OUTPUT=""

# run_case <название> <ожидаемый код> [docker-опции через переменную DOCKER_OPTS] -- <аргументы приложения>
run_case() {
    local name="$1" expected="$2"
    shift 2
    # shellcheck disable=SC2086
    LAST_OUTPUT=$(docker run --rm $DOCKER_OPTS "$IMAGE" "$@" 2>&1)
    local code=$?
    total=$((total + 1))
    if [ "$code" -eq "$expected" ]; then
        echo "OK   $name (код $code)"
        pass=$((pass + 1))
    else
        echo "FAIL $name (ожидали $expected, получили $code)"
    fi
}

# check_output <название> <условие: yes/no>
check() {
    total=$((total + 1))
    if [ "$2" = "yes" ]; then
        echo "OK   $1"
        pass=$((pass + 1))
    else
        echo "FAIL $1"
    fi
}

# 1. успешный запрос: код 0 и тишина
run_case "успешный запрос" 0 --login alice --password qwerty --action read --resource A.B.C --volume 10
[ -z "$LAST_OUTPUT" ] && silent=yes || silent=no
check "при успехе приложение ничего не выводит" "$silent"

# 2. отказ в доступе: код 5
run_case "отказ в доступе" 5 --login bob --password hunter2 --action write --resource A.B --volume 10

# 3. справка: код 1 и текст справки
run_case "вывод справки" 1 --help
case "$LAST_OUTPUT" in *"--login"*"--password"*) help=yes ;; *) help=no ;; esac
check "справка перечисляет аргументы приложения" "$help"

# 4. неверный формат запуска: справка приложения и код 1 (а не 127 из kotlinx-cli)
run_case "неверный формат запуска" 1 --bogus

# 5. переменная окружения доходит до приложения: неверный пароль к базе, код 9
DOCKER_OPTS="-e SPRING_DATASOURCE_PASSWORD=wrong" \
run_case "ошибка подключения к базе" 9 --login alice --password qwerty --action read --resource A.B.C --volume 10

echo "$pass/$total"
[ "$pass" -eq "$total" ]
