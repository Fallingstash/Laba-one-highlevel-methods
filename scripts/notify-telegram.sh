#!/bin/bash
# Отправляет в Telegram итог выполнения workflow (и об успехе, и об ошибке).
#   bash scripts/notify-telegram.sh "Сборка=success" "Анализ=failure" ...
# Каждый аргумент: <название шага>=<результат job: success|failure|cancelled|skipped>.
# Общий итог "успех" только если все результаты равны success.
# Нужны переменные окружения TELEGRAM_BOT_TOKEN и TELEGRAM_CHAT_ID (секреты репозитория).
# Для проверки без интернета адрес API можно заменить: TELEGRAM_API_URL=http://localhost:8080
set -e

: "${TELEGRAM_BOT_TOKEN:?Не задан TELEGRAM_BOT_TOKEN (секрет репозитория)}"
: "${TELEGRAM_CHAT_ID:?Не задан TELEGRAM_CHAT_ID (секрет репозитория)}"
[ "$#" -gt 0 ] || { echo "Использование: notify-telegram.sh <название>=<результат> ..." >&2; exit 2; }

API_URL="${TELEGRAM_API_URL:-https://api.telegram.org}"

overall="success"
details=""
for item in "$@"; do
    name="${item%=*}"
    result="${item##*=}"
    case "$result" in
        success) icon="✅" ;;
        skipped) icon="⏭️"; overall="failure" ;;
        *)       icon="❌"; overall="failure" ;;
    esac
    details="$details
$icon $name: $result"
done

if [ "$overall" = "success" ]; then
    headline="✅ Успех: $GITHUB_WORKFLOW"
else
    headline="❌ Ошибка: $GITHUB_WORKFLOW"
fi

ref="${GITHUB_HEAD_REF:-$GITHUB_REF_NAME}"
sha_short="${GITHUB_SHA:0:7}"
run_url="${GITHUB_SERVER_URL:-https://github.com}/${GITHUB_REPOSITORY}/actions/runs/${GITHUB_RUN_ID}"

message="$headline

Репозиторий: ${GITHUB_REPOSITORY}
Событие: ${GITHUB_EVENT_NAME}
Ветка: ${ref}
Коммит: ${sha_short}
Автор: ${GITHUB_ACTOR}
$details

$run_url"

response=$(mktemp)
trap 'rm -f "$response"' EXIT

# токен находится только в адресе запроса; в сообщения об ошибках он не попадает
status=$(curl -sS --max-time 20 -o "$response" -w '%{http_code}' \
    --data-urlencode "chat_id=${TELEGRAM_CHAT_ID}" \
    --data-urlencode "text=${message}" \
    --data-urlencode "disable_web_page_preview=true" \
    "${API_URL}/bot${TELEGRAM_BOT_TOKEN}/sendMessage") || status="000"

if [ "$status" != "200" ]; then
    echo "Не удалось отправить уведомление в Telegram (HTTP $status): $(head -c 300 "$response" 2>/dev/null)" >&2
    exit 1
fi

echo "Уведомление отправлено: $overall"
