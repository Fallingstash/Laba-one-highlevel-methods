#!/bin/bash
# Печатает соль и SHA-256 хэш для пары логин/пароль (значения вписываются в миграцию V3 или в новую миграцию Flyway).
#   bash scripts/gen-hash.sh <логин> <пароль>
set -e
cd "$(dirname "$0")/.."
source scripts/config.sh

[ "$#" -eq 2 ] || { echo "Использование: gen-hash.sh <логин> <пароль>" >&2; exit 2; }

# GenHash лежит в тестовых исходниках (в приложение не входит); exec-maven-plugin вызывается напрямую
$MVN -B -ntp -q test-compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java \
    -Dexec.mainClass=com.example.accesscontrol.tools.GenHash \
    -Dexec.classpathScope=test \
    "-Dexec.args=$1 $2"
