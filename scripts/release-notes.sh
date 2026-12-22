#!/bin/bash
# Печатает текст GitHub Release в stdout.
#   bash scripts/release-notes.sh <версия> <образ без тега> <digest образа> <полный sha коммита>
set -e

VERSION="${1:?версия}"
IMAGE="${2:?образ, например user/access-control}"
DIGEST="${3:?digest образа}"
SHA="${4:?sha коммита}"

cat <<NOTES
## Access Control $VERSION

**Docker-образ:** \`docker.io/$IMAGE:$VERSION\`
Тег: \`$VERSION\` · digest: \`$DIGEST\`
Репозиторий образов: https://hub.docker.com/r/$IMAGE

**Коммит:** $SHA (образ и jar собраны из этого коммита, проверки пройдены)

### Запуск в Docker

\`\`\`bash
docker run --rm $IMAGE:$VERSION --login alice --password qwerty --action read --resource A.B.C --volume 10
echo \$?
\`\`\`

### Запуск fat JAR (без lib/ и classpath)

В файл \`access-control-$VERSION.jar\` (Spring Boot) упакованы все зависимости: Kotlin, kotlinx-cli, Spring, Hibernate, Flyway, Logback и драйвер H2. Подготовка базы не нужна: при первом запросе приложение само создаёт файл \`./data/access.mv.db\` и накатывает миграции Flyway (схема и демонстрационные данные).

\`\`\`bash
java -jar access-control-$VERSION.jar --login alice --password qwerty --action read --resource A.B.C --volume 10
echo \$?
\`\`\`

Журнал работы пишется в файл \`./logs/access-control.log\` (другой путь: переменная окружения \`ACCESS_LOG_PATH\`), в консоль приложение ничего не выводит.

Контрольные суммы SHA-256: файл \`SHA256SUMS\`.
NOTES
