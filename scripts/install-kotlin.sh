#!/bin/bash
# Устанавливает компилятор Kotlin версии KOTLIN_VERSION (см. config.sh) и проверяет SHA-256 архива.
# Каталог установки: $KOTLIN_HOME (по умолчанию ~/.kotlinc/<версия>). В GitHub Actions каталог bin
# добавляется в PATH следующих шагов. Повторный запуск ничего не скачивает.
set -e
cd "$(dirname "$0")/.."
source scripts/config.sh

TARGET="${KOTLIN_HOME:-$HOME/.kotlinc/$KOTLIN_VERSION}"

if [ ! -x "$TARGET/bin/kotlinc" ]; then
    tmp=$(mktemp -d)
    trap 'rm -rf "$tmp"' EXIT

    echo "Скачиваю Kotlin $KOTLIN_VERSION ..."
    curl -fsSL -o "$tmp/kotlin.zip" "$KOTLIN_URL"

    expected=$(curl -fsSL "$KOTLIN_URL.sha256" | awk '{print $1}')
    actual=$(sha256sum "$tmp/kotlin.zip" | awk '{print $1}')
    if [ "$expected" != "$actual" ]; then
        echo "Контрольная сумма Kotlin не совпала: ожидали $expected, получили $actual" >&2
        exit 1
    fi

    unzip -q "$tmp/kotlin.zip" -d "$tmp"
    mkdir -p "$(dirname "$TARGET")"
    rm -rf "$TARGET"
    mv "$tmp/kotlinc" "$TARGET"
fi

if [ -n "$GITHUB_PATH" ]; then
    echo "$TARGET/bin" >> "$GITHUB_PATH"
fi

"$TARGET/bin/kotlinc" -version
