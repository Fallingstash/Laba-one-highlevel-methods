package com.example.accesscontrol.infrastructure

import com.example.accesscontrol.application.port.StorageException
import com.example.accesscontrol.application.port.StorageFailureKind
import com.zaxxer.hikari.pool.HikariPool
import org.flywaydb.core.api.FlywayException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.BeanCreationException
import java.sql.SQLException

class StorageFailureTranslatorTest {

    @Test
    fun shouldTreatPoolInitializationFailureAsConnectionError() {
        val error = BeanCreationException("dataSource", "boom", HikariPool.PoolInitializationException(SQLException("no db")))
        assertEquals(StorageFailureKind.CONNECTION, StorageFailureTranslator.kindOf(error))
    }

    @Test
    fun shouldTreatSqlStateOfConnectionClassAsConnectionError() {
        val error = RuntimeException(SQLException("link failure", "08001"))
        assertEquals(StorageFailureKind.CONNECTION, StorageFailureTranslator.kindOf(error))
    }

    @Test
    fun shouldTreatMigrationFailureAsQueryError() {
        assertEquals(StorageFailureKind.QUERY, StorageFailureTranslator.kindOf(FlywayException("migration failed")))
    }

    @Test
    fun shouldTreatUnknownFailureAsQueryError() {
        assertEquals(StorageFailureKind.QUERY, StorageFailureTranslator.kindOf(IllegalStateException("x")))
    }

    @Test
    fun shouldReturnResultWhenNothingFails() {
        assertEquals(42, StorageFailureTranslator.translate { 42 })
    }

    @Test
    fun shouldRethrowStorageExceptionAsIs() {
        val original = StorageException(StorageFailureKind.QUERY, "already translated")
        val thrown = assertThrows(StorageException::class.java) { StorageFailureTranslator.translate { throw original } }
        assertSame(original, thrown)
    }

    @Test
    fun shouldWrapRuntimeExceptionAndKeepCause() {
        val cause = FlywayException("migration failed")
        val thrown = assertThrows(StorageException::class.java) { StorageFailureTranslator.translate { throw cause } }
        assertEquals(StorageFailureKind.QUERY, thrown.kind)
        assertSame(cause, thrown.cause)
    }
}
