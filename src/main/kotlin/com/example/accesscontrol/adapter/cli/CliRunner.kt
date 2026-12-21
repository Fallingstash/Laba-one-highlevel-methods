package com.example.accesscontrol.adapter.cli

import com.example.accesscontrol.application.CheckAccessUseCase
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Component
import java.io.PrintStream

/**
 * Весь сценарий запуска «аргументы -> код ответа» без завершения процесса.
 * Вывод (только справка) идёт в [out], поэтому его можно подменить в тестах.
 */
@Component
class CliRunner @Autowired constructor(
    private val useCase: CheckAccessUseCase,
    private val out: PrintStream
) {
    fun run(args: Array<String>): ExitCode = when (val command = CliArgumentsParser.parse(args)) {
        is CliCommand.ShowHelp -> {
            out.println(HelpPrinter.text())
            ExitCode.HELP
        }
        is CliCommand.Check -> ExitCodeMapper.map(useCase.check(command.request))
    }
}
