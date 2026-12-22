#!/bin/bash
# Сквозные тесты: создают тестовую базу, запускают target/app.jar и проверяют код ответа (нужна сборка).
cd "$(dirname "$0")/.." || exit 1
source scripts/config.sh
[ -f "$APP_JAR" ] || { echo "Нет $APP_JAR: сначала bash scripts/build.sh" >&2; exit 1; }

TEST_DB_DIR=./target/test-db
export ACCESS_DB_PATH="$TEST_DB_DIR/access"
# журнал тестовых запусков пишется в build-каталог, а не в ./logs
export ACCESS_LOG_PATH="$TEST_DB_DIR/all-runs.log"

# База создаётся приложением при первом запуске (H2 создаёт файл, Flyway накатывает миграции),
# отдельная подготовка не нужна. Каталог чистим, чтобы начать с нуля.
rm -rf "$TEST_DB_DIR"
mkdir -p "$TEST_DB_DIR"

# «сломанная» база: в схеме уже есть чужая таблица users без истории Flyway, миграции применить нельзя
printf 'CREATE TABLE users (x INT);\n' > "$TEST_DB_DIR/broken.sql"
h2_run_script "jdbc:h2:file:$TEST_DB_DIR/broken" "$TEST_DB_DIR/broken.sql"

pass=0
total=0

# check <название> <ожидаемый код> <аргументы программы...>
# Перед вызовом можно задать окружение: ACCESS_DB_PATH=... check ...
check() {
    local name="$1" expected="$2"
    shift 2
    java -jar "$APP_JAR" "$@" >/dev/null 2>&1
    local code=$?
    total=$((total + 1))
    if [ "$code" -eq "$expected" ]; then
        echo "OK   $name (код $code)"
        pass=$((pass + 1))
    else
        echo "FAIL $name (ожидали $expected, получили $code)"
    fi
}

# по одному кейсу на каждый код ответа 0-10
# первый запуск создаёт базу и накатывает миграции Flyway, остальные используют её
check "успех (первый запуск создаёт базу)" 0 --login alice --password qwerty  --action read   --resource A.B.C --volume 10
check "справка"               1 --help
check "неверный пароль"       2 --login alice --password wrong   --action read   --resource A.B.C --volume 10
check "неверный логин"        3 --login nobody --password qwerty --action read   --resource A.B.C --volume 10
check "неизвестное действие"  4 --login alice --password qwerty  --action delete --resource A.B.C --volume 10
check "нет доступа"           5 --login bob   --password hunter2 --action write  --resource A.B   --volume 10
check "несуществующий ресурс" 6 --login alice --password qwerty  --action read   --resource A.X   --volume 10
check "неверный формат пути"  7 --login alice --password qwerty  --action read   --resource A..B  --volume 10
check "превышение объёма"     8 --login alice --password qwerty  --action read   --resource A.B.C --volume 21
SPRING_DATASOURCE_PASSWORD=wrong \
check "база недоступна (пароль)" 9 --login alice --password qwerty  --action read   --resource A.B.C --volume 10
ACCESS_DB_PATH="$TEST_DB_DIR/broken" \
check "ошибка миграции/SQL"  10 --login alice --password qwerty  --action read   --resource A.B.C --volume 10

# неверный формат запуска: справка приложения и код 1, а не 127 из kotlinx-cli
check "неизвестный флаг"      1 --bogus
check "не все флаги"          1 --login alice
# объём проверяется приложением, а не парсером
check "объём не число"        7 --login alice --password qwerty  --action read   --resource A.B.C --volume abc
check "объём отрицательный"   7 --login alice --password qwerty  --action read   --resource A.B.C --volume -5
# справке база не нужна
ACCESS_DB_PATH="$TEST_DB_DIR/missing" \
check "справка без базы"      1 --help

# приложение «тихое»: в консоль (stdout и stderr) ничего не попадает, журнал пишется в файл
LOG_FILE_FOR_TEST="$TEST_DB_DIR/app.log"
rm -f "$LOG_FILE_FOR_TEST"
output=$(ACCESS_LOG_PATH="$LOG_FILE_FOR_TEST" java -jar "$APP_JAR" --login alice --password qwerty --action read --resource A.B.C --volume 10 2>&1)
total=$((total + 1))
if [ -z "$output" ]; then echo "OK   при успехе в консоль ничего не выводится"; pass=$((pass + 1)); else echo "FAIL в консоль выведено: $output"; fi
total=$((total + 1))
if [ -s "$LOG_FILE_FOR_TEST" ]; then echo "OK   журнал записан в файл"; pass=$((pass + 1)); else echo "FAIL журнал не записан в $LOG_FILE_FOR_TEST"; fi
total=$((total + 1))
if grep -q "qwerty" "$LOG_FILE_FOR_TEST"; then echo "FAIL пароль попал в журнал"; else echo "OK   пароль в журнал не попадает"; pass=$((pass + 1)); fi

echo "$pass/$total"
[ "$pass" -eq "$total" ]
