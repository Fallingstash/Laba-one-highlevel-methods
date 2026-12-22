package com.example.accesscontrol.infrastructure

import com.example.accesscontrol.application.port.StorageException
import com.example.accesscontrol.application.port.StorageFailureKind

/**
 * Переводит любые сбои JPA, Hibernate, Flyway и пула соединений в [StorageException] (для JDBC это же делает Database). Подключение, миграции и запросы теперь запускаются лениво (при первом обращении к базе),
 * поэтому ошибка может прийти и как исключение запроса, и как ошибка создания бина.
 */
object StorageFailureTranslator {

    /** Исключения, которые означают «до базы не достучались» (код ответа 9). Всё остальное: ошибка запроса (10). */
    private val CONNECTION_FAILURES = setOf(
        "PoolInitializationException",
        "CannotGetJdbcConnectionException",
        "JDBCConnectionException",
        "CannotCreateTransactionException"
    )

    fun <T> translate(block: () -> T): T =
        try {
            block()
        } catch (e: StorageException) {
            throw e
        } catch (e: RuntimeException) {
            val kind = kindOf(e)
            val message = when (kind) {
                StorageFailureKind.CONNECTION -> "Не удалось подключиться к базе данных: ${e.message}"
                StorageFailureKind.QUERY -> "Ошибка работы с базой данных: ${e.message}"
            }
            throw StorageException(kind, message, e)
        }

    fun kindOf(error: Throwable): StorageFailureKind {
        val chain = generateSequence(error) { it.cause }.take(MAX_CAUSE_DEPTH)
        val isConnection = chain.any { cause ->
            cause.javaClass.simpleName in CONNECTION_FAILURES ||
                (cause is java.sql.SQLException && cause.sqlState?.startsWith("08") == true)
        }
        return if (isConnection) StorageFailureKind.CONNECTION else StorageFailureKind.QUERY
    }

    private const val MAX_CAUSE_DEPTH = 20
}
