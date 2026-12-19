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

В файл \`access-control-$VERSION.jar\` упакованы Kotlin, kotlinx-cli и драйвер H2. Базу данных создают скриптами из этого же релиза, используя сам jar:

\`\`\`bash
mkdir -p data
java -cp access-control-$VERSION.jar org.h2.tools.RunScript -url jdbc:h2:file:./data/access -user sa -password "" -script init.sql
java -cp access-control-$VERSION.jar org.h2.tools.RunScript -url jdbc:h2:file:./data/access -user sa -password "" -script fill.sql
java -jar access-control-$VERSION.jar --login alice --password qwerty --action read --resource A.B.C --volume 10
\`\`\`

Контрольные суммы SHA-256: файл \`SHA256SUMS\`.
NOTES
