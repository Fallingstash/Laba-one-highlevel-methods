# CI/CD: GitHub Actions, Docker Hub, GitHub Release

## 1. Что устроено

```mermaid
flowchart LR
    PR[pull request в main] --> CI
    subgraph CI [ci.yml]
        B1[Сборка JAR] --> T1[Модульные тесты]
        T1 --> E1[test.sh]
        S1[SonarCloud] 
    end
    CI --> N1[Telegram]

    PUSH[push в main] --> V
    subgraph CD [cd.yml]
        V[verify: сборка, тесты, test.sh, SonarCloud, артефакт] --> D[docker: сборка, проверка контейнеров, публикация]
        D --> R[release: GitHub Release с jar]
    end
    R --> N2[Telegram]
```

| Файл | Назначение |
|------|------------|
| `.github/workflows/ci.yml` | проверка pull request в `main`: сборка, JUnit, `test.sh`, SonarCloud, Telegram |
| `.github/workflows/cd.yml` | выпуск при push в `main`: проверки, образ, релиз, Telegram |
| `.github/actions/setup/action.yml` | общий шаг: JDK 21 и кэш Maven (`actions/setup-java` с `cache: maven`) |
| `Dockerfile`, `.dockerignore` | образ приложения |
| `sonar-project.properties` | настройки анализа |
| `pom.xml`, `mvnw` | сборка и зависимости: Maven и Maven Wrapper |
| `scripts/*.sh` | вся логика сборки (через `./mvnw`), тестов, Docker и уведомлений; workflow только вызывают скрипты |

Основная ветка в обоих workflow: `main`. Если в репозитории основная ветка называется иначе, замените имя в `on:` обоих файлов.

## 2. Как выполнены требования задания

| Требование | Где реализовано |
|------------|-----------------|
| CI при открытии и обновлении PR | `ci.yml`: `pull_request`, типы `opened`, `synchronize`, `reopened` |
| Сборка JAR, JUnit, `test.sh` | шаги `Build JAR`, `Unit tests (JUnit)`, `Application tests (test.sh)` вызывают `scripts/build.sh`, `scripts/run-tests.sh`, `scripts/test.sh` |
| Анализ качества | SonarCloud (`sonarqube-scan-action`, `-Dsonar.qualitygate.wait=true`: провал quality gate роняет workflow) |
| Telegram об успехе и об ошибке | job `notify` с `if: always()`, скрипт `scripts/notify-telegram.sh` |
| `Dockerfile`, аргументы и коды завершения | `ENTRYPOINT ["java","-jar","/app/app.jar"]` в exec-форме, код приложения = код контейнера |
| Проверка образа до публикации | job `docker`: шаг `scripts/docker-test.sh` запускает контейнеры: успех (0), отказ в доступе (5), справка (1), неверный формат запуска (1), недоступная база (9, неверный пароль к базе) |
| Публикация только после проверок того же коммита | `cd.yml`: `verify` повторяет все проверки для публикуемого коммита; `docker` и `release` имеют `needs` на него; публикация образа идёт после проверки контейнеров |
| Образ и артефакт из одного коммита | jar собирается один раз в `verify`; SHA-256 передаётся через outputs и проверяется в `docker` и `release`; метка образа `org.opencontainers.image.revision` проверяется на равенство `GITHUB_SHA`; релиз создаётся с `--target $GITHUB_SHA` |
| GitHub Release со ссылкой на образ и тегом | `scripts/release-notes.sh`, `gh release create` |
| Артефакт в релизе | `access-control-<версия>.jar`, `SHA256SUMS` (база создаётся приложением, миграции внутри jar) |
| Секреты | `DOCKERHUB_*`, `TELEGRAM_*`, `SONAR_TOKEN` берутся из Repository Secrets |
| Кэширование | кэш `~/.m2` через `actions/setup-java` (`cache: maven`) |
| Бонус: fat JAR | `target/app.jar` (Spring Boot fat jar) содержит Kotlin, Spring, `kotlinx-cli` и драйвер H2; запускается `java -jar` без `lib/` и classpath |

Версия образа и релиза: `v1.0.<номер запуска CD>`; образ также получает тег `latest`.

## 3. Настройка сервисов (один раз)

### 3.1. Docker Hub

1. Зарегистрироваться на hub.docker.com, создать **публичный** репозиторий `access-control` (имя `access-control` записано в `cd.yml` в переменной `IMAGE` jobs `docker` и `release`; если назовёте репозиторий иначе, замените его в обоих местах).
2. *Account settings → Personal access tokens → Generate new token* с правом записи (Read & Write).
3. В GitHub: *Settings → Secrets and variables → Actions → New repository secret*:
   * `DOCKERHUB_USERNAME`: имя пользователя;
   * `DOCKERHUB_TOKEN`: созданный токен.

### 3.2. Telegram

1. В Telegram написать `@BotFather`, команда `/newbot`, получить токен бота. Это секрет `TELEGRAM_BOT_TOKEN`.
2. Написать любое сообщение своему боту (или добавить бота в группу и написать там).
3. Открыть в браузере `https://api.telegram.org/bot<ТОКЕН>/getUpdates` и найти `"chat":{"id":...}`. Это секрет `TELEGRAM_CHAT_ID` (у групп число отрицательное).
4. Добавить оба значения в Repository Secrets.

### 3.3. SonarCloud (SonarQube Cloud)

1. Войти на sonarcloud.io через GitHub, импортировать организацию и репозиторий, создать проект.
2. Способ анализа выбрать **GitHub Actions** и **отключить Automatic Analysis** в настройках проекта (иначе сканер из CI выдаст ошибку о конфликте).
3. Получить токен и сохранить как секрет `SONAR_TOKEN`.
4. В `sonar-project.properties` заменить `REPLACE_WITH_ORGANIZATION_KEY` и `REPLACE_WITH_PROJECT_KEY` реальными значениями (workflow специально падает, пока заглушки на месте).
5. Если организация в регионе США, добавить в `env` шага сканирования `SONAR_HOST_URL: https://sonarqube.us`.

### 3.4. Защита основной ветки (по желанию)

*Settings → Branches → Branch protection rules* для `main`: потребовать успешные проверки `Build and tests` и `SonarCloud analysis`. Тогда слить pull request с красным CI нельзя.

## 4. Проверка и типичные проблемы

| Ситуация | Что делать |
|----------|------------|
| CI красный на шаге Sonar: «Заполните sonar.organization» | заменить заглушки в `sonar-project.properties` |
| «You are running CI analysis while Automatic Analysis is enabled» | отключить Automatic Analysis в проекте SonarCloud |
| `denied: requested access to the resource is denied` при публикации | неверный `DOCKERHUB_USERNAME`/`DOCKERHUB_TOKEN`, токен без права записи или репозиторий создан под другим именем |
| `Не удалось отправить уведомление в Telegram (HTTP 400)` | неверный `TELEGRAM_CHAT_ID` или бот не получал сообщений от этого чата |
| Повторный запуск CD после частичного успеха | номер запуска (`run_number`) тот же, релиз с таким тегом может уже существовать: запустить CD заново через новый push или удалить неполный релиз и тег |
| Нужно проверить образ вручную | `bash scripts/build.sh && bash scripts/docker-build.sh <имя:тег> && bash scripts/docker-test.sh <имя:тег>` (jar берётся из `target/app.jar`) |

## 5. Что было проверено при разработке (до миграции на Maven)

* Синтаксис и выражения workflow проверены `actionlint` 1.7.12 (с `shellcheck` для встроенных команд), все скрипты в `scripts/` проходят `shellcheck` без замечаний.
* Сборка, 217 модульных тестов и 16 сквозных тестов проходят с Kotlin 2.4.20.
* fat jar запускается из пустого каталога без `lib/` и classpath (коды 0, 5, 1).
* Команды `Dockerfile` для создания базы из `app.jar` выполнены вручную; `docker-test.sh` и `docker-build.sh` проверены на подставном `docker`, включая случай расхождения кодов; `notify-telegram.sh` проверен на локальном макете API Telegram (успех, ошибка, пропуск, HTTP 400, недоступный сервер, отсутствие токена).
* **Не проверялись** (требуют реальных аккаунтов и сервисов): сборка образа настоящим Docker, публикация в Docker Hub, анализ SonarCloud, создание релиза и доставка сообщений в Telegram. Первый реальный запуск покажет возможные ошибки настройки секретов.

> После миграции на Spring Boot и Maven (лабораторная №7) сборка и тесты выполняются через `./mvnw`, см. `doc/lab7/spring-maven.md`. Пункты выше про `kotlinc`, `lib/` и 217 тестов описывают состояние до миграции.
