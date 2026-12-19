# Консольное приложение для доступа к ресурсам (данные в базе H2)

## Авторы

* Александр Солдатов, ПИ-241
* Арестова Елена, ПИ-241

## Описание

Консольное приложение на Kotlin проверяет, может ли пользователь выполнить действие над ресурсом.
Пользователи, дерево ресурсов и права хранятся во встроенной файловой базе данных H2 и читаются через стандартный JDBC (`java.sql`, без ORM).
Программа работает «тихо»: выводит только справку, в остальных случаях возвращает статус-код.
Пароли хранятся как SHA-256 с индивидуальной случайной солью.

Подробности: схема и ER-диаграмма, выбор СУБД, изменения в коде в `doc/lab6/sql-plan.md`.

## Требования к окружению

* JDK с утилитой `jar` (проверено на 25)
* Компилятор `kotlinc` (проверено на 2.4.20)
* Bash: Git Bash или WSL
* Доступ в интернет при первом запуске: скрипты сами скачивают в `lib/` `kotlinx-cli` 0.3.6, драйвер H2 2.2.220 и (для тестов) JUnit 1.12.2 с Maven Central и сверяют SHA-1 (`scripts/fetch-deps.sh`). Jar-файлы в репозиторий не добавляются.

## Структура проекта

```
src/
├── domain/            предметная область: Action, ResourcePath, Resource, Grant, UserAccount, PermissionPolicy
├── application/       сценарий CheckAccessUseCase, AccessRequest, AccessResult
│   └── port/          интерфейсы: UserRepository, ResourceRepository, PasswordHasher, StorageException
├── adapter/cli/       разбор аргументов, справка, запуск (CliRunner), коды возврата (ExitCode, ExitCodeMapper)
├── infrastructure/    SHA-256, генерация соли, hex
│   └── jdbc/          Database, DatabaseUrls, JdbcUserRepository, JdbcResourceRepository
└── Main.kt            точка входа и сборка зависимостей (composition root)
scripts/
├── init.sql           схема базы
├── fill.sql           тестовые данные
├── init-db.sh         создание и заполнение базы
├── build.sh, run.sh, test.sh, build-tests.sh, run-tests.sh   сборка, запуск, тесты
├── docker-build.sh, docker-test.sh                           сборка и проверка Docker-образа
├── notify-telegram.sh, release-notes.sh                      уведомления и текст релиза
└── install-kotlin.sh, fetch-deps.sh, config.sh               установка компилятора и зависимостей
.github/
├── workflows/ci.yml   проверка pull request
├── workflows/cd.yml   выпуск при push в main
└── actions/setup/     общий шаг: JDK, Kotlin, зависимости, кэш
Dockerfile             образ приложения (fat jar + база H2)
sonar-project.properties  настройки анализа SonarCloud
tests/                 модульные тесты JUnit 5 (структура пакетов повторяет src/)
tools/GenHash.kt       инструмент: соль и хэш для пары логин/пароль (в приложение не входит)
doc/                   lab2 (анализ SOLID, планы), lab5 (testable.md), lab6 (sql-plan.md)
lib/                   сюда скачиваются зависимости (в git не хранятся)
data/                  файл базы H2 (создаётся init-db.sh, в git не хранится)
```

`domain` и `application` не используют `java.sql`, `kotlinx.cli`, `println` и `exitProcess`.
Проверка: `grep -rn "java.sql\|kotlinx.cli\|exitProcess\|println" src/domain src/application` ничего не находит.

## Быстрый старт

```bash
bash scripts/init-db.sh      # создать и заполнить базу (data/access.mv.db)
bash scripts/build.sh        # собрать app.jar
java -jar app.jar --login alice --password qwerty --action read --resource A.B.C --volume 10
echo $?                      # 0
```

Файл базы по умолчанию `./data/access.mv.db` (путь считается от текущего каталога, поэтому запускать из корня проекта). Другой файл: переменная окружения `ACCESS_DB_PATH` (путь без расширения), её понимают и приложение, и `init-db.sh`.

Без интернета: положить `kotlinx-cli-jvm-0.3.6.jar`, `h2-2.2.220.jar` (и для тестов `junit-platform-console-standalone-1.12.2.jar`) в `lib/` вручную, тогда скачивание пропускается.
Дополнительные опции компилятора можно передать через `KOTLINC_OPTS`, например `KOTLINC_OPTS="-jvm-target 17" bash scripts/build.sh`.

### Аргументы

| Флаг | Описание |
|------|----------|
| `--login` | Логин |
| `--password` | Пароль |
| `--action` | `read`, `write` или `execute` (строчными буквами) |
| `--resource` | Путь через точки, например `A.B.C`; имя до 20 символов из `A-Z a-z 0-9 _` |
| `--volume` | Объём, целое неотрицательное число |
| `-h`, `--help` | Справка |

Все пять флагов обязательны и передаются в виде пар «флаг значение» (форма `--login=alice` не поддерживается).

### Коды ответа

| Описание | Код |
|----------|-----|
| Успешное выполнение | 0 |
| Запрошена справка или неверный формат запуска | 1 |
| Неверный пароль | 2 |
| Неверный логин | 3 |
| Неизвестное действие над ресурсом | 4 |
| Нет доступа | 5 |
| Несуществующий ресурс | 6 |
| Некорректный формат ресурса или объёма | 7 |
| Превышение максимального объёма | 8 |
| Ошибка подключения к базе данных | 9 |
| Ошибка SQL-запроса | 10 |

## Тестовые данные (`scripts/fill.sql`)

```
A (100)
├── B (50)
│   └── C (20)
└── D (30)
Docs (200)
└── Reports (100)
```

| Логин | Пароль | Права |
|-------|--------|-------|
| `alice` | `qwerty` | `A`: read, write |
| `bob` | `hunter2` | `A.B`: read; `Docs`: execute |

Новый пользователь: собрать `tools/GenHash.kt` вместе с `src/` через `kotlinc`, выполнить `kotlin -cp <каталог> GenHash <логин> <пароль>` и вписать соль и хэш в `scripts/fill.sql`.

## Тесты

```bash
bash scripts/run-tests.sh   # модульные: 217 тестов JUnit 5 на H2 в памяти
bash scripts/test.sh        # сквозные: создают тестовую базу в build/test-db, запускают app.jar (16 кейсов, нужна сборка)
```

* Модульные тесты используют `scripts/init.sql` и `scripts/fill.sql`, поэтому проверяются и SQL, и схема.
* Один класс: `bash scripts/run-tests.sh --select-class domain.ResourcePathTest`.
* Отчёт о тестопригодности: `doc/lab5/testable.md`.

## CI/CD и Docker

Подробная инструкция по настройке секретов и сервисов: `doc/ci-cd.md`.

### Локальные команды

```bash
bash scripts/init-db.sh        # создать базу (один раз)
bash scripts/build.sh          # сборка app.jar (fat jar: Kotlin, kotlinx-cli, драйвер H2 внутри)
bash scripts/run-tests.sh      # модульные тесты JUnit
bash scripts/test.sh           # тесты всего приложения (создаёт тестовую базу в build/test-db)
```

### Docker

```bash
bash scripts/build.sh
docker build -t <DOCKERHUB_USERNAME>/access-control:v1.0.0 .      # или: bash scripts/docker-build.sh <имя:тег>
docker run --rm <DOCKERHUB_USERNAME>/access-control:v1.0.0 --login alice --password qwerty --action read --resource A.B.C --volume 10
echo $?                                                           # код завершения приложения (0)
bash scripts/docker-test.sh <DOCKERHUB_USERNAME>/access-control:v1.0.0   # проверка кодов 0, 5, 1, 1, 9
```

Аргументы после имени образа передаются приложению (`ENTRYPOINT` в exec-форме), код завершения контейнера равен коду приложения.
Образ содержит готовую базу H2 (создаётся при сборке образа теми же `init.sql` и `fill.sql`).

Публичный репозиторий образов: https://hub.docker.com/r/<DOCKERHUB_USERNAME>/access-control

### Workflow

| | CI (`ci.yml`) | CD (`cd.yml`) |
|-|---------------|---------------|
| Основная ветка | `main` | `main` |
| Запуск | открытие и обновление pull request в `main` | push в `main` (например, слияние pull request) |
| Шаги | сборка JAR, модульные тесты, `test.sh`, SonarCloud, Telegram | сборка JAR, модульные тесты, `test.sh`, SonarCloud (quality gate), сборка и проверка образа, публикация образа, GitHub Release с jar, Telegram |

**Условие публикации.** Образ, релиз и jar публикуются только если в том же запуске CD для того же коммита успешно прошли: сборка, модульные тесты, `test.sh`, quality gate SonarCloud и запуск контейнеров из собранного образа (коды 0, 5, 1 совпали с ожидаемыми). Jobs `docker` и `release` зависят от `verify` через `needs`, поэтому при любом провале они не запускаются. Образ и jar в релизе собраны из одного коммита: jar строится один раз в `verify`, его SHA-256 проверяется перед сборкой образа и перед созданием релиза, а коммит записан в метку образа и в тег релиза.

Секреты репозитория: `DOCKERHUB_USERNAME`, `DOCKERHUB_TOKEN`, `TELEGRAM_BOT_TOKEN`, `TELEGRAM_CHAT_ID`, `SONAR_TOKEN`.

Релиз содержит самодостаточный fat jar (`java -jar access-control-<версия>.jar` без `lib/` и classpath), скрипты базы и `SHA256SUMS`.

## Принятые решения

* Доступ по умолчанию закрыт; право на родителя действует на всех потомков, право на потомка не даёт доступа к родителю (правило в `PermissionPolicy`, в базе наследование не хранится).
* Права сравниваются по сегментам пути, поэтому право на `A.B` не распространяется на `A.BX`.
* `kotlinx-cli` при ошибке аргументов сам завершает процесс с кодом 127, поэтому форма аргументов проверяется до вызова библиотеки; при ошибке выводится справка и возвращается код 1.
* Значения `--action` и `--volume` читаются как строки и проверяются сценарием, чтобы получать коды 4 и 7.
* Объём `0` допустим; отрицательный и нечисловой объём даёт код 7.
* Подключение к базе ленивое: справка (`-h`) работает без базы.
* `IFEXISTS=TRUE` в URL: отсутствие файла базы это ошибка подключения (код 9), а не молчаливое создание пустой базы.
* Пока база недоступна, код 9 или 10 возвращается раньше проверок формата (пользователя ищут первым).
* Встроенная H2 открывается одним процессом: два одновременных запуска на одном файле дадут второму код 9.
* Значение аргумента `-h` или `--help` (например, пароль) воспринимается как запрос справки.

10.
* Телеграмм-бот не подключался, в связи с трудностью работы с мессенджером из-за ограничений.

