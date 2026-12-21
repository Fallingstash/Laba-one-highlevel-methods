#!/bin/bash
# Создаёт файл базы H2 и заполняет его: scripts/init.sql (схема), затем scripts/fill.sql (данные).
# Существующая база с тем же именем удаляется. Путь по умолчанию ./data/access,
# другой задаётся переменной ACCESS_DB_PATH (без расширения).
# Использует драйвер H2 из target/app.jar (если jar ещё не собран, соберёт его).
set -e
cd "$(dirname "$0")/.."
source scripts/config.sh
build_jar

mkdir -p "$(dirname "$DB_PATH")"
rm -f "$DB_PATH.mv.db" "$DB_PATH.trace.db"

for script in scripts/init.sql scripts/fill.sql; do
    h2_run_script "jdbc:h2:file:$DB_PATH" "$script"
done

echo "База создана: $DB_PATH.mv.db"
