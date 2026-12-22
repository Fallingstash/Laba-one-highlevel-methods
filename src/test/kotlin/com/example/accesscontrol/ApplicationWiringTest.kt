package com.example.accesscontrol

import com.example.accesscontrol.adapter.cli.CliApplicationRunner
import com.example.accesscontrol.adapter.cli.CliRunner
import com.example.accesscontrol.adapter.cli.ExitCode
import com.example.accesscontrol.application.CheckAccessUseCase
import com.example.accesscontrol.application.port.PasswordHasher
import com.example.accesscontrol.application.port.ResourceRepository
import com.example.accesscontrol.application.port.UserRepository
import com.example.accesscontrol.infrastructure.jpa.JpaResourceRepository
import com.example.accesscontrol.infrastructure.jpa.JpaUserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import java.nio.file.Files

/**
 * Проверка DI и миграций: Spring поднимает весь контекст (без ручных new), при первом запросе сам создаёт
 * файл H2 и накатывает Flyway, а CliRunner через JPA возвращает правильные коды ответа.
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

    private fun request(
        login: String = "alice", password: String = "qwerty", action: String = "read",
        resource: String = "A.B.C", volume: String = "10"
    ) = arrayOf(
        "--login", login, "--password", password, "--action", action,
        "--resource", resource, "--volume", volume
    )

    @Test
    fun shouldInjectJpaImplementationsIntoPorts() {
        assertInstanceOf(JpaUserRepository::class.java, users)
        assertInstanceOf(JpaResourceRepository::class.java, resources)
    }

    @Test
    fun shouldCreateAllBeansOfTheApplication() {
        listOf(cliRunner, useCase, hasher, applicationRunner).forEach { assertNotNull(it) }
    }

    @Test
    fun shouldReturnOkWhenAccessIsGranted() {
        assertEquals(ExitCode.OK, cliRunner.run(request()))
    }

    @Test
    fun shouldReturnWrongPasswordWhenPasswordIsIncorrect() {
        assertEquals(ExitCode.WRONG_PASSWORD, cliRunner.run(request(password = "wrong")))
    }

    @Test
    fun shouldReturnWrongLoginWhenLoginIsUnknown() {
        assertEquals(ExitCode.WRONG_LOGIN, cliRunner.run(request(login = "nobody")))
    }

    @Test
    fun shouldReturnNoAccessWhenUserHasNoSuchPermission() {
        assertEquals(
            ExitCode.NO_ACCESS,
            cliRunner.run(request(login = "bob", password = "hunter2", action = "write", resource = "A.B"))
        )
    }

    @Test
    fun shouldReturnNoResourceWhenResourceDoesNotExist() {
        assertEquals(ExitCode.NO_RESOURCE, cliRunner.run(request(resource = "A.X")))
    }

    @Test
    fun shouldReturnVolumeExceededWhenVolumeIsAboveMaximum() {
        assertEquals(ExitCode.VOLUME_EXCEEDED, cliRunner.run(request(volume = "21")))
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun databaseProperties(registry: DynamicPropertyRegistry) {
            // файла базы ещё нет: его создаст H2, а схему и данные накатит Flyway при первом запросе
            val path = Files.createTempDirectory("lab-wiring").resolve("access").toString().replace('\\', '/')
            registry.add("access.db.path") { path }
        }
    }
}
