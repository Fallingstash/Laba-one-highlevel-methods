package com.example.accesscontrol.support

import com.example.accesscontrol.infrastructure.jdbc.Database
import org.flywaydb.core.Flyway
import java.util.UUID

/** Базы H2 в памяти для тестов. Схема и данные создаются теми же миграциями Flyway, что и в приложении. */
object TestDatabase {

    /** URL новой базы в памяти со схемой и данными из миграций src/main/resources/db/migration. */
    fun filledUrl(): String {
        val url = memoryUrl()
        Flyway.configure()
            .dataSource(url, USER, PASSWORD)
            .locations("classpath:db/migration")
            .load()
            .migrate()
        return url
    }

    /** URL новой базы в памяти без таблиц: подключение работает, но любой запрос к таблицам падает. */
    fun emptyUrl(): String = memoryUrl()

    fun filled(): Database = Database(filledUrl())

    fun empty(): Database = Database(emptyUrl())

    const val USER = "sa"
    const val PASSWORD = ""

    // DB_CLOSE_DELAY=-1: база живёт, пока не завершится JVM, даже когда все соединения закрыты
    private fun memoryUrl() = "jdbc:h2:mem:${UUID.randomUUID()};DB_CLOSE_DELAY=-1"
}
