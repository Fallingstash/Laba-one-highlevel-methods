# Консольное приложение для доступа к ресурсам (данные в базе H2)

## Авторы

* Александр Солдатов, ПИ-241
* Арестова Елена, ПИ-241

## Описание

Консольное приложение на Kotlin (Spring Boot используется только как DI-контейнер и точка входа, сборка через Maven) проверяет, может ли пользователь выполнить действие над ресурсом.
Пользователи, дерево ресурсов и права хранятся во встроенной файловой базе данных H2 и читаются через стандартный JDBC (`java.sql`, без ORM).
Программа работает «тихо»: выводит только справку, в остальных случаях возвращает статус-код.
Пароли хранятся как SHA-256 с индивидуальной случайной солью.

Подробности: схема и ER-диаграмма, выбор СУБД, изменения в коде в `doc/lab6/sql-plan.md`; миграция на Spring Boot и Maven в `doc/lab7/spring-maven.md`.

## Требования к окружению

* JDK 21 или новее (проверка: `java -version`)
* Maven устанавливать не нужно: используется Maven Wrapper (`mvnw` / `mvnw.cmd`), он сам скачает Maven 3.9.9 при первом запуске
* Bash (Git Bash или WSL) для скриптов из `scripts/`
* Доступ в интернет при первой сборке: Maven скачивает зависимости (Spring Boot, kotlinx-cli, H2, JUnit) в `~/.m2`

## Структура проекта

```
pom.xml                         описание проекта Maven: зависимости, плагины, Spring Boot
mvnw, mvnw.cmd, .mvn/wrapper/   Maven Wrapper
src/main/
├── kotlin/com/example/accesscontrol/
│   ├── AccessControlApplication.kt   @SpringBootApplication и main(): запуск контекста и код завершения
│   ├── domain/            предметная область: Action, ResourcePath, Resource, Grant, UserAccount, PermissionPolicy (без Spring)
│   ├── application/       @Service CheckAccessUseCase, AccessRequest, AccessResult
│   │   └── port/          интерфейсы: UserRepository, ResourceRepository, PasswordHasher, StorageException
│   ├── adapter/cli/       CliRunner (@Component), CliApplicationRunner (CommandLineRunner), разбор аргументов,
│   │                      справка, коды возврата, CliOutputConfig (@Configuration)
│   └── infrastructure/    @Component Sha256PasswordHasher, SaltGenerator, HexCodec
│       └── jdbc/          DatabaseConfig (@Configuration, @Bean Database), Database, DatabaseUrls,
│                          @Repository JdbcUserRepository и JdbcResourceRepository
└── resources/
    ├── application.properties   настройки Spring Boot (без веб-сервера и баннера, пути к базе и журналу)
    └── logback-spring.xml       логирование только в файл
src/test/kotlin/…               модульные тесты JUnit 5 + ApplicationWiringTest (проверка DI)
                                + tools/GenHash.kt (соль и хэш для нового пользователя, в приложение не входит)
scripts/
├── init.sql, fill.sql              схема и тестовые данные базы
├── init-db.sh                      создание и заполнение базы
├── build.sh, run.sh, run-tests.sh, test.sh   сборка, запуск, модульные и сквозные тесты
├── gen-hash.sh                     соль и хэш пароля для fill.sql
├── docker-build.sh, docker-test.sh           сборка и проверка Docker-образа
├── notify-telegram.sh, release-notes.sh      уведомления и текст релиза
└── config.sh                       общие настройки скриптов
.github/                        CI (ci.yml), CD (cd.yml), общий шаг setup (JDK 21 + кэш Maven)
Dockerfile                      образ приложения (fat jar + база H2)
sonar-project.properties        настройки анализа SonarCloud
doc/                            lab2 (SOLID), lab5 (testable.md), lab6 (sql-plan.md), lab7 (spring-maven.md), ci-cd.md
data/                           файл базы H2 (создаётся init-db.sh, в git не хранится)
logs/                           журнал приложения (создаётся при запуске, в git не хранится)
target/                         результат сборки Maven: target/app.jar (в git не хранится)
```

`domain` не зависит ни от Spring, ни от JDBC, ни от CLI. `application` не использует `java.sql`, `kotlinx.cli`, `println` и `exitProcess`; из внешних библиотек там только аннотации Spring (`@Service`, `@Autowired`) и фасад журнала SLF4J.
Проверка: `grep -rn "java.sql\|kotlinx.cli\|exitProcess\|println\|springframework" src/main/kotlin/com/example/accesscontrol/domain` ничего не находит.

## Быстрый старт

```bash
./mvnw clean package -DskipTests   # собрать fat jar: target/app.jar (в Windows: mvnw.cmd ...)
bash scripts/init-db.sh            # создать и заполнить базу (data/access.mv.db)
java -jar target/app.jar --login alice --password qwerty --action read --resource A.B.C --volume 10
echo $?                            # 0
```

То же через скрипты: `bash scripts/build.sh`, `bash scripts/init-db.sh`, `bash scripts/run.sh <аргументы>`.
Запуск без jar: `./mvnw spring-boot:run -Dspring-boot.run.arguments="--login alice --password qwerty --action read --resource A.B.C --volume 10"`.

Файл базы по умолчанию `./data/access.mv.db` (путь считается от текущего каталога, поэтому запускать из корня проекта). Другой файл: переменная окружения `ACCESS_DB_PATH` (путь без расширения), её понимают и приложение, и `init-db.sh`.

### Логирование

Приложение ничего не пишет в консоль, кроме справки. Журнал (Logback + SLF4J) пишется в файл `./logs/access-control.log` с ротацией по размеру и дате (настройки в `src/main/resources/logback-spring.xml`). Другой путь: переменная окружения `ACCESS_LOG_PATH`. В журнал попадают запрос (логин, действие, ресурс, объём; **пароль не пишется**), результат проверки, ошибки хранилища со стеком и код завершения.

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

Новый пользователь: `bash scripts/gen-hash.sh <логин> <пароль>` (запускает `GenHash` через Maven) и вписать соль и хэш в `scripts/fill.sql`.

## Тесты

```bash
bash scripts/run-tests.sh   # модульные тесты JUnit 5 через ./mvnw test (H2 в памяти) + проверка Spring DI
bash scripts/test.sh        # сквозные: создают тестовую базу в target/test-db, запускают target/app.jar (нужна сборка)
```

* Модульные тесты используют `scripts/init.sql` и `scripts/fill.sql`, поэтому проверяются и SQL, и схема.
* `ApplicationWiringTest` поднимает настоящий контекст Spring (`@SpringBootTest`) и проверяет, что зависимости внедрены контейнером и приложение отвечает правильными кодами.
* Один класс: `bash scripts/run-tests.sh -Dtest=ResourcePathTest`.
* Отчёты: `target/surefire-reports`.
* Отчёт о тестопригодности: `doc/lab5/testable.md`.

## CI/CD и Docker

Подробная инструкция по настройке секретов и сервисов: `doc/ci-cd.md`.

### Локальные команды

```bash
bash scripts/build.sh          # ./mvnw clean package -DskipTests -> target/app.jar (fat jar: Spring Boot, Kotlin, kotlinx-cli, H2 внутри)
bash scripts/init-db.sh        # создать базу (один раз)
bash scripts/run-tests.sh      # модульные тесты JUnit (./mvnw test)
bash scripts/test.sh           # тесты всего приложения (создаёт тестовую базу в target/test-db)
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
Образ содержит готовую базу H2 (создаётся при сборке образа теми же `init.sql` и `fill.sql`). Журнал внутри контейнера пишется в `/app/logs/access-control.log`, в консоль ничего не выводится.

Публичный репозиторий образов: https://hub.docker.com/r/<DOCKERHUB_USERNAME>/access-control

### Workflow

| | CI (`ci.yml`) | CD (`cd.yml`) |
|-|---------------|---------------|
| Основная ветка | `main` | `main` |
| Запуск | открытие и обновление pull request в `main` | push в `main` (например, слияние pull request) |
| Шаги | сборка JAR (Maven), модульные тесты, `test.sh`, SonarCloud, Telegram | сборка JAR (Maven), модульные тесты, `test.sh`, SonarCloud (quality gate), сборка и проверка образа, публикация образа, GitHub Release с jar, Telegram |

**Условие публикации.** Образ, релиз и jar публикуются только если в том же запуске CD для того же коммита успешно прошли: сборка, модульные тесты, `test.sh`, quality gate SonarCloud и запуск контейнеров из собранного образа (коды 0, 5, 1 совпали с ожидаемыми). Jobs `docker` и `release` зависят от `verify` через `needs`, поэтому при любом провале они не запускаются. Образ и jar в релизе собраны из одного коммита: jar строится один раз в `verify`, его SHA-256 проверяется перед сборкой образа и перед созданием релиза, а коммит записан в метку образа и в тег релиза.

Секреты репозитория: `DOCKERHUB_USERNAME`, `DOCKERHUB_TOKEN`, `TELEGRAM_BOT_TOKEN`, `TELEGRAM_CHAT_ID`, `SONAR_TOKEN`.

Релиз содержит самодостаточный Spring Boot fat jar (`java -jar access-control-<версия>.jar` без `lib/` и classpath), скрипты базы и `SHA256SUMS`.

## Принятые решения

* Spring Boot используется только как DI-контейнер и точка входа: без web (`spring.main.web-application-type=none`), без баннера, без автоконфигурации БД (`Database` создаётся вручную в `DatabaseConfig`).
* Аргументы командной строки обрабатывает `CliApplicationRunner` (`CommandLineRunner`); он же реализует `ExitCodeGenerator`. Код завершения возвращает `SpringApplication.exit(context)` в `main()`: контекст закрывается (вместе с ним закрывается `Database`), затем процесс завершается этим кодом.
* `CliRunner` оставлен отдельным классом без зависимости от Spring-интерфейсов, чтобы его можно было проверять обычными модульными тестами.
* Репозитории и сценарий получают зависимости через конструктор (`@Autowired constructor`), `new` для сервисов нигде не используется (кроме самих тестов и `@Bean`-метода в конфигурации).
* Драйвер H2 лежит внутри Spring Boot fat jar (`BOOT-INF/lib`), поэтому скрипты базы запускаются через `PropertiesLauncher` с `-Dloader.main=org.h2.tools.RunScript` (см. `scripts/config.sh`).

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

* Телеграмм-бот не подключался, в связи с трудностью работы с мессенджером из-за ограничений.

