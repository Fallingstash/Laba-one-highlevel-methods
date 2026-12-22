package com.example.accesscontrol

import com.example.accesscontrol.adapter.cli.CliRunner
import com.example.accesscontrol.adapter.cli.ExitCode
import com.example.accesscontrol.application.port.ResourceRepository
import com.example.accesscontrol.application.port.UserRepository
import com.example.accesscontrol.infrastructure.jdbc.JdbcResourceRepository
import com.example.accesscontrol.infrastructure.jdbc.JdbcUserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import java.nio.file.Files

/**
 * Прежняя JDBC-реализация подключается переключателем access.storage=jdbc без изменений
 * в application, domain и adapter: меняются только бины infrastructure.
 */
@SpringBootTest(properties = ["access.storage=jdbc", "access.log.file=target/test-logs/access-control-jdbc.log"])
class JdbcStorageModeTest {

    @Autowired
    private lateinit var cliRunner: CliRunner

    @Autowired
    private lateinit var users: UserRepository

    @Autowired
    private lateinit var resources: ResourceRepository

    private val args = arrayOf(
        "--login", "alice", "--password", "qwerty", "--action", "read", "--resource", "A.B.C", "--volume", "10"
    )

    @Test
    fun shouldInjectJdbcImplementationsIntoPorts() {
        assertInstanceOf(JdbcUserRepository::class.java, users)
        assertInstanceOf(JdbcResourceRepository::class.java, resources)
    }

    @Test
    fun shouldGrantAccessThroughJdbcAfterMigration() {
        assertEquals(ExitCode.OK, cliRunner.run(args))
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun databaseProperties(registry: DynamicPropertyRegistry) {
            val path = Files.createTempDirectory("lab-jdbc").resolve("access").toString().replace('\\', '/')
            registry.add("access.db.path") { path }
        }
    }
}
