# Лабораторная работа №7: миграция на Spring Boot и Maven

## 1. Что изменилось

| Было | Стало |
|------|-------|
| `kotlinc` и скрипты `build.sh`/`fetch-deps.sh` | Maven (`pom.xml`, `mvnw`), плагины `kotlin-maven-plugin` и `spring-boot-maven-plugin` |
| `src/`, `tests/`, `tools/` с пакетами `domain`, `application`, … | стандартная структура Maven: `src/main/kotlin`, `src/test/kotlin`, `src/main/resources`; корневой пакет `com.example.accesscontrol` |
| зависимости в `lib/` (скачивались скриптом, проверка SHA-1) | зависимости в `pom.xml`, кэш в `~/.m2` |
| `app.jar` в корне | `target/app.jar` (Spring Boot fat jar) |
| сборка объектов вручную в `Main.kt` | Spring IoC/DI: `@Service`, `@Repository`, `@Component`, `@Configuration`, `@Bean` |
| `println` и `System.out` | справка в консоль, остальное в файл через SLF4J и Logback |

## 2. Слои и аннотации

| Слой | Класс | Аннотация | Зачем |
|------|-------|-----------|-------|
| domain | `Action`, `ResourcePath`, `Resource`, `Grant`, `UserAccount`, `PermissionPolicy` | нет | предметная область не знает о Spring |
| application | `CheckAccessUseCase` | `@Service` | бизнес-сценарий; порты `UserRepository`, `ResourceRepository`, `PasswordHasher` внедряются по интерфейсам |
| infrastructure | `Sha256PasswordHasher` | `@Component` | реализация порта `PasswordHasher` |
| infrastructure.jdbc | `JdbcUserRepository`, `JdbcResourceRepository` | `@Repository` | реализации портов доступа к данным |
| infrastructure.jdbc | `DatabaseConfig` | `@Configuration`, `@Bean` | создаёт единственный `Database` из свойства `access.db.path`; Spring закрывает его при остановке контекста |
| adapter.cli | `CliRunner` | `@Component` | сценарий «аргументы -> код ответа» |
| adapter.cli | `CliApplicationRunner` | `@Component`, `CommandLineRunner`, `ExitCodeGenerator` | получает аргументы от Spring Boot и запоминает код ответа |
| adapter.cli | `CliOutputConfig` | `@Configuration`, `@Bean` | поток вывода справки (`System.out`) как внедряемая зависимость |

Зависимости направлены внутрь: `adapter` и `infrastructure` знают о `application`, `application` знает о `domain`, обратных зависимостей нет.

## 3. Внедрение зависимостей

Все сервисы получают зависимости через конструктор с `@Autowired`. В коде приложения нет `new` для сервисов и репозиториев: `new` остался только в `@Bean`-методах конфигурации и в тестах, где объекты специально собираются вручную (модульные тесты без Spring).

Граф зависимостей, который собирает Spring:

```
CliApplicationRunner -> CliRunner -> CheckAccessUseCase -> JdbcUserRepository ----\
                          |                |-> JdbcResourceRepository ----------> Database (DatabaseConfig)
                          |                \-> Sha256PasswordHasher
                          \-> PrintStream (CliOutputConfig)
```

## 4. Запуск и код завершения

```kotlin
fun main(args: Array<String>) {
    val context = runApplication<AccessControlApplication>(*args)
    exitProcess(SpringApplication.exit(context))
}
```

1. Spring Boot создаёт бины и вызывает `CliApplicationRunner.run(args)`.
2. Runner передаёт аргументы в `CliRunner`, запоминает `ExitCode`.
3. `SpringApplication.exit(context)` берёт код у `ExitCodeGenerator`, закрывает контекст (закрывается `Database`) и возвращает код.
4. `exitProcess` завершает процесс этим кодом.

Настройки `application.properties`: `spring.main.web-application-type=none` (веб-сервер не нужен), `spring.main.banner-mode=off`, `spring.main.log-startup-info=false` (в консоль ничего лишнего).

## 5. Логирование

* Фасад SLF4J, реализация Logback (входят в `spring-boot-starter`).
* `src/main/resources/logback-spring.xml`: только файловый appender (`RollingFileAppender`, ротация по размеру 5 МБ и дате, хранение 14 дней, общий лимит 100 МБ), консольного appender нет, `NopStatusListener` не даёт Logback выводить служебные сообщения в консоль.
* Файл журнала: `./logs/access-control.log`, путь меняется переменной `ACCESS_LOG_PATH`.
* Что пишется: запрос (без пароля, с очисткой переводов строк), результат проверки, сбои хранилища со стеком (`ERROR`), итоговый код завершения.

## 6. Maven: основные команды

| Команда | Что делает |
|---------|-----------|
| `./mvnw clean` | удаляет `target/` |
| `./mvnw compile` | компилирует Kotlin |
| `./mvnw test` | модульные тесты JUnit 5 (в том числе `ApplicationWiringTest`) |
| `./mvnw package -DskipTests` | собирает fat jar `target/app.jar` без тестов |
| `./mvnw spring-boot:run -Dspring-boot.run.arguments="..."` | запуск без сборки jar |
| `java -jar target/app.jar ...` | запуск fat jar |

В Windows вместо `./mvnw` используйте `mvnw.cmd`. Если Maven установлен, команды `mvn ...` работают так же.

## 7. Скрипты

| Скрипт | Изменение |
|--------|-----------|
| `build.sh` | `./mvnw clean package -DskipTests` |
| `run-tests.sh` | `./mvnw test`, аргументы передаются Maven (`-Dtest=ИмяКласса`) |
| `run.sh` | `java -jar target/app.jar` |
| `test.sh` | запускает `target/app.jar`; добавлены проверки: консоль пуста, журнал записан, пароль не в журнале |
| `init-db.sh` | драйвер H2 берётся из fat jar через `PropertiesLauncher` |
| `docker-build.sh`, `Dockerfile` | копируют `target/app.jar`, создают каталог журнала |
| `gen-hash.sh` | новый: запуск `GenHash` через Maven вместо `kotlinc` |
| `install-kotlin.sh`, `fetch-deps.sh`, `build-tests.sh` | удалены: компилятор и зависимости теперь скачивает Maven |

## 8. CI/CD

Шаги workflow остались прежними по смыслу (сборка, JUnit, `test.sh`, SonarCloud, Docker, Release, Telegram). Изменено: общий шаг `setup` ставит только JDK 21 с кэшем Maven (`cache: maven`), jar берётся из `target/app.jar`, отчёты JUnit из `target/surefire-reports`, `sonar-project.properties` указывает на `src/main/kotlin` и `src/test/kotlin`.

## 9. Ограничения и замечания

* Версии: Spring Boot 3.5.6, Kotlin 2.2.0, Java 21. Версию Spring Boot можно поднять в `<parent>` в `pom.xml`.
* Драйвер H2 в fat jar вложен как `BOOT-INF/lib/h2-*.jar`, поэтому `java -cp app.jar org.h2.tools.RunScript` не работает; используйте `PropertiesLauncher` (см. `scripts/config.sh`).
* Версия H2 теперь задаётся Spring Boot, а не скриптом (раньше 2.2.220). Файл базы нужно пересоздать (`bash scripts/init-db.sh`), старый может быть несовместим.
