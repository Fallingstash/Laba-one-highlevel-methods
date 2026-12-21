package com.example.accesscontrol.infrastructure.jdbc

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class DatabaseConfig {

    /**
     * Единственный экземпляр [Database] на приложение. Spring сам вызывает его close() при закрытии
     * контекста, поэтому соединение закрывается без ручного use { } в main().
     */
    @Bean
    fun database(@Value("\${access.db.path}") path: String): Database =
        Database(DatabaseUrls.h2File(path))
}
