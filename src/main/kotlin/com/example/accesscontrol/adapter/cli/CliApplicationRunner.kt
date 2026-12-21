package com.example.accesscontrol.adapter.cli

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.CommandLineRunner
import org.springframework.boot.ExitCodeGenerator
import org.springframework.stereotype.Component

/**
 * Мост между Spring Boot и [CliRunner]: Spring передаёт сюда аргументы командной строки,
 * код ответа запоминается и отдаётся через [ExitCodeGenerator], а процесс завершает main().
 */
@Component
class CliApplicationRunner @Autowired constructor(
    private val cliRunner: CliRunner
) : CommandLineRunner, ExitCodeGenerator {

    private var lastExitCode: ExitCode = ExitCode.OK

    override fun run(vararg args: String) {
        lastExitCode = cliRunner.run(arrayOf(*args))
        log.info("Приложение завершает работу с кодом {} ({})", lastExitCode.code, lastExitCode)
    }

    override fun getExitCode(): Int = lastExitCode.code

    private companion object {
        val log = LoggerFactory.getLogger(CliApplicationRunner::class.java)
    }
}
