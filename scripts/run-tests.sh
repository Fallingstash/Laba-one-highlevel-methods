#!/bin/bash
# Модульные тесты (JUnit 5) через Maven. Код возврата не нулевой, если есть упавшие тесты.
# Тесты работают с базой H2 в памяти и используют scripts/init.sql и scripts/fill.sql.
# Аргументы передаются Maven, например один класс:
#   bash scripts/run-tests.sh -Dtest=ResourcePathTest
# Отчёты: target/surefire-reports
set -e
cd "$(dirname "$0")/.."
source scripts/config.sh

$MVN -B -ntp test "$@"
