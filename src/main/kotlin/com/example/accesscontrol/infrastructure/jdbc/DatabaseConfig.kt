package com.example.accesscontrol.infrastructure.jdbc

import org.flywaydb.core.Flyway
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** Конфигурация JDBC-реализации (access.storage=jdbc). По умолчанию используется JPA, см. infrastructure.jpa. */
@Configuration
@ConditionalOnProperty(prefix = "access", name = ["storage"], havingValue = "jdbc")
class DatabaseConfig {

    /**
     * Единственный экземпляр [Database]. Схему и данные создают те же миграции Flyway, что и для JPA,
     * поэтому перед созданием соединения они применяются явно. Spring закрывает Database при остановке контекста.
     */
    @Bean
    fun database(
        @Value("\${spring.datasource.url}") url: String,
        @Value("\${spring.datasource.username}") user: String,
        @Value("\${spring.datasource.password:}") password: String,
        flyway: Flyway
    ): Database {
        flyway.migrate()
        return Database(url, user, password)
    }
}
