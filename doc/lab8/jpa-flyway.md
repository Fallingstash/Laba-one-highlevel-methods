# Лабораторная работа №8: JPA (Hibernate) и миграции Flyway

## 1. Что сделано

| Требование | Реализация |
|------------|------------|
| JPA и ORM вместо ручного SQL | Spring Data JPA + Hibernate: `spring-boot-starter-data-jpa` |
| Миграции Flyway | `flyway-core`, файлы в `src/main/resources/db/migration`, применяются автоматически при первом запросе к базе |
| База H2 | файловая H2, путь в `access.db.path` (`ACCESS_DB_PATH`) |
| Минимум 3 сущности | `UserEntity`, `ResourceEntity`, `PermissionEntity` |
| Связи | `User` 1:N `Permission` (`@OneToMany`/`@ManyToOne`), `Resource` 1:N `Permission`, `Resource` 1:N `Resource` (дерево: `parent`, `children`) |
| `id` с генерацией, базовые поля, ограничения | `@Id @GeneratedValue(IDENTITY)`, `createdAt`, `nullable`, `unique`, `length` в `@Column` |
| Репозитории `JpaRepository` | `UserJpaRepository`, `ResourceJpaRepository`, `PermissionJpaRepository` |
| Методы по именованию | `findByLogin`, `existsByLogin`, `findByPath`, `existsByPath`, `findAllByParentId`, `findAllByUserId`, `existsByUserIdAndResourceIdAndAction` |
| `V1__init.sql`, `V2__add_relations.sql` | таблицы; уникальные ключи, внешние ключи, проверки, индексы. Дополнительно `V3__seed_demo_data.sql` (демонстрационные данные) |
| Новая реализация репозиториев через JPA | адаптеры `JpaUserRepository`, `JpaResourceRepository` реализуют порты `application.port` |
| Без Lombok | сущности написаны на Kotlin вручную |

## 2. Схема миграций

* **V1** создаёт `users`, `resources`, `permissions` (у каждой `id BIGINT IDENTITY`, `created_at`).
* **V2** добавляет `UNIQUE` (логин, путь, тройка пользователь+ресурс+действие), внешние ключи (`ON DELETE CASCADE` для прав), `CHECK` (формат имени ресурса, объём >= 0, допустимые действия) и индексы по внешним ключам.
* **V3** вставляет пользователей `alice` и `bob`, дерево ресурсов и права (те же данные, что раньше лежали в `scripts/fill.sql`).

Hibernate работает в режиме `ddl-auto=validate`: он только проверяет, что сущности совпадают со схемой, а менять схему может только Flyway. Применённые миграции править нельзя (Flyway сверяет контрольные суммы), любое изменение схемы оформляется новой миграцией `V4__...`.

## 3. Слои и где лежат сущности

Требование задания: сущности в доменном слое. В проекте уже есть доменная модель (`UserAccount`, `Resource`, `Grant`, `ResourcePath`), которая не знает о хранении. Если пометить её аннотациями JPA, домен зависел бы от `jakarta.persistence`, а Kotlin-классам пришлось бы подстраиваться под требования Hibernate (no-arg, открытые классы, изменяемые поля). Поэтому сделано разделение:

| Слой | Что лежит | Зависит от |
|------|-----------|-----------|
| domain | `UserAccount`, `Resource`, `Grant`, `PermissionPolicy`: правила предметной области | ничего |
| application | `CheckAccessUseCase`, порты `UserRepository`, `ResourceRepository` | domain |
| infrastructure.jpa (data-слой) | `*Entity` (модель хранения), `*JpaRepository` (Spring Data), адаптеры портов | application, domain, JPA |

Адаптер переводит `UserEntity`/`PermissionEntity` в доменные `UserAccount`/`Grant` и обратно. Это цена за чистый домен: небольшое количество кода-маппера в `JpaUserRepository`.

## 3.1 Ленивая загрузка

* Связи `@ManyToOne` и `@OneToMany` объявлены `LAZY`.
* Запрос `findAllByUserId` помечен `@EntityGraph(attributePaths = ["resource"])`: путь ресурса нужен адаптеру вне транзакции, поэтому ресурс подгружается тем же запросом (проверяет `JpaRepositoriesTest.shouldLoadResourceTogetherWithPermission`).
* `spring.jpa.open-in-view=false`: консольному приложению этот механизм не нужен.

## 4. Насколько сильна связность слоёв

JPA-реализация стала основной, прежняя JDBC-реализация сохранена и включается через `access.storage=jdbc`. Что пришлось менять в других слоях:

| Слой | Изменения | Вывод |
|------|-----------|-------|
| domain | **нет** | модель не знает, как её хранят |
| application | **нет** (`CheckAccessUseCase`, порты, `StorageException` остались как были) | сценарий зависит только от интерфейсов |
| adapter.cli | **нет** | CLI не знает о базе |
| infrastructure | новые `jpa/*`, `StorageFailureTranslator`; `jdbc/*` получили условие `@ConditionalOnProperty` и `@Lazy` | вся работа с хранилищем изолирована здесь |
| конфигурация | `pom.xml`, `application.properties`, миграции Flyway | настройка, не код |
| тесты | `TestDatabase` теперь использует Flyway вместо SQL-скриптов; остальные тесты слоёв domain, application, adapter не менялись | порты позволяют проверять сценарий на фейках |

Итог: связность слабая, «сильно сломалось» только то, что и должно было: инфраструктурный слой. Переключение реализации сводится к одному свойству `access.storage` (`jpa` или `jdbc`), `JdbcStorageModeTest` подтверждает, что код ответа не меняется.

Места, где абстракция «протекала» и их пришлось решать:

1. **Ошибки.** Раньше `Database` превращал `SQLException` в `StorageException` с видом `CONNECTION` или `QUERY`. С JPA приходят другие исключения (Hibernate, Spring, Flyway, Hikari), поэтому появился `StorageFailureTranslator`: он ищет в цепочке причин ошибку инициализации пула, `CannotGetJdbcConnectionException`, `SQLState 08xxx` (это 9) и считает всё остальное ошибкой запроса или миграции (это 10). Контракт кодов ответа в `application` не изменился.
2. **Время подключения.** Hibernate и Flyway по умолчанию стартуют вместе с контекстом и требуют базу даже для `--help`. Решение: `spring.main.lazy-initialization=true` и `@Lazy` у репозиториев Spring Data, чтобы база открывалась при первом запросе.
3. **Схема.** Таблица `permissions` получила собственный `id` (JPA нужен суррогатный ключ сущности) и поле `created_at`; `UNIQUE` на тройку заменил составной первичный ключ. SQL JDBC-реализации от этого не изменился.
4. **Автоматическое создание базы.** Параметр `IFEXISTS=TRUE` убран: Flyway должен уметь создать схему при первом запуске. Поэтому код 9 теперь означает «до базы не достучались» (например, неверный пароль), а не «нет файла».

## 5. Как это работает при запуске

1. `main()` запускает контекст, все бины ленивые, `CliApplicationRunner` вызывает `CliRunner`.
2. `CliRunner` разбирает аргументы; для справки база не нужна.
3. Для проверки доступа `CheckAccessUseCase` обращается к `JpaUserRepository`. Первый вызов Spring Data поднимает `DataSource` (Hikari, H2 создаёт файл), Flyway накатывает V1, V2, V3, Hibernate проверяет схему (`validate`).
4. Ошибки на любом из шагов превращаются в `StorageException` и затем в код ответа 9 или 10.

## 6. Проверка

```bash
bash scripts/run-tests.sh   # SchemaTest, JpaRepositoriesTest, JpaAdaptersTest, StorageFailureTranslatorTest, ApplicationWiringTest, JdbcStorageModeTest и прежние тесты
bash scripts/build.sh && bash scripts/test.sh   # сквозные: код 0, код 9 (неверный пароль к базе), код 10 (конфликт со схемой)
```

## 7. Замечания

* Сборку и тесты проверьте локально: Maven в среде разработки этого файла не запускался.
* Демонстрационные данные лежат в миграции `V3`, поэтому они появляются в любой новой базе. В реальном проекте их выносят в отдельный каталог миграций, подключаемый профилем.
* Файл базы прежней версии (создан скриптами `init.sql`/`fill.sql`) нужно удалить: в нём нет таблицы истории Flyway и приложение вернёт код 10.
