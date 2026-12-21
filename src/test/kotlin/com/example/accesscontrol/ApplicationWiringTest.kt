package com.example.accesscontrol

import com.example.accesscontrol.adapter.cli.CliApplicationRunner
import com.example.accesscontrol.adapter.cli.CliRunner
import com.example.accesscontrol.adapter.cli.ExitCode
import com.example.accesscontrol.application.CheckAccessUseCase
import com.example.accesscontrol.application.port.PasswordHasher
import com.example.accesscontrol.application.port.ResourceRepository
import com.example.accesscontrol.application.port.UserRepository
import com.example.accesscontrol.infrastructure.jdbc.JdbcResourceRepository
import com.example.accesscontrol.infrastructure.jdbc.JdbcUserRepository
import org.h2.tools.RunScript
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import java.nio.charset.StandardCharsets
import java.nio.file.Files

/**
 * Проверка DI: Spring поднимает весь контекст (без ручных new), репозитории подключаются к настоящему
 * файлу H2, созданному из scripts/init.sql и scripts/fill.sql, а CliRunner возвращает правильные коды.
 */
@SpringBootTest(properties = ["access.log.file=target/test-logs/access-control.log"])
class ApplicationWiringTest {

    @Autowired
    private lateinit var cliRunner: CliRunner

    @Autowired
    private lateinit var useCase: CheckAccessUseCase

    @Autowired
    private lateinit var users: UserRepository

    @Autowired
    private lateinit var resources: ResourceRepository

    @Autowired
    private lateinit var hasher: PasswordHasher

    @Autowired
    private lateinit var applicationRunner: CliApplicationRunner

    private fun request(volume: String) = arrayOf(
        "--login", "alice", "--password", "qwerty", "--action", "read",
        "--resource", "A.B.C", "--volume", volume
    )

    @Test
    fun shouldInjectJdbcImplementationsIntoPorts() {
        assertInstanceOf(JdbcUserRepository::class.java, users)
        assertInstanceOf(JdbcResourceRepository::class.java, resources)
    }

    @Test
    fun shouldCreateAllBeansOfTheApplication() {
        listOf(cliRunner, useCase, hasher, applicationRunner).forEach { assertNotNull(it) }
    }

    @Test
    fun shouldReturnOkWhenAccessIsGrantedThroughSpringBeans() {
        assertEquals(ExitCode.OK, cliRunner.run(request("10")))
    }

    @Test
    fun shouldReturnVolumeExceededThroughSpringBeans() {
        assertEquals(ExitCode.VOLUME_EXCEEDED, cliRunner.run(request("21")))
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun databaseProperties(registry: DynamicPropertyRegistry) {
            val path = Files.createTempDirectory("lab-wiring").resolve("access").toString().replace('\\', '/')
            val url = "jdbc:h2:file:$path"
            RunScript.execute(url, "sa", "", "scripts/init.sql", StandardCharsets.UTF_8, false)
            RunScript.execute(url, "sa", "", "scripts/fill.sql", StandardCharsets.UTF_8, false)
            registry.add("access.db.path") { path }
        }
    }
}
