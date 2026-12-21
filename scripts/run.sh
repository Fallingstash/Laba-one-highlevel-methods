#!/bin/bash
# Запуск приложения: bash scripts/run.sh --login alice --password qwerty --action read --resource A.B.C --volume 10
cd "$(dirname "$0")/.." || exit 1
source scripts/config.sh
[ -f "$APP_JAR" ] || { echo "Нет $APP_JAR: сначала bash scripts/build.sh" >&2; exit 1; }
exec java -jar "$APP_JAR" "$@"
