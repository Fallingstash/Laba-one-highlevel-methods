#!/bin/bash
# Сборка fat jar: target/app.jar (Maven, тесты пропускаются; их запускает scripts/run-tests.sh).
# Дополнительные опции Maven можно передать аргументами: bash scripts/build.sh -Djava.version=21
set -e
cd "$(dirname "$0")/.."
source scripts/config.sh

$MVN -B -ntp clean package -DskipTests "$@"

echo "Собрано: $APP_JAR"
