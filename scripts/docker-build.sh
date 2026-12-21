#!/bin/bash
# Собирает Docker-образ из готового target/app.jar (сначала bash scripts/build.sh).
#   bash scripts/docker-build.sh <имя:тег>
# В образ записывается метка с коммитом (org.opencontainers.image.revision), по ней
# видно, из какого коммита собран образ.
set -e
cd "$(dirname "$0")/.."

IMAGE="${1:?Использование: docker-build.sh <имя:тег>}"
[ -f target/app.jar ] || { echo "Нет target/app.jar: сначала bash scripts/build.sh" >&2; exit 1; }

REVISION="${GITHUB_SHA:-$(git rev-parse HEAD 2>/dev/null || echo unknown)}"

docker build \
    --label "org.opencontainers.image.revision=$REVISION" \
    --label "org.opencontainers.image.title=access-control" \
    -t "$IMAGE" .
