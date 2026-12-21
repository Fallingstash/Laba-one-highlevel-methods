package com.example.accesscontrol

import org.springframework.boot.SpringApplication
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import kotlin.system.exitProcess

/** Корень компонентов: Spring сканирует этот пакет и вложенные (domain не сканируется: там нет аннотаций). */
@SpringBootApplication
class AccessControlApplication

/**
 * Точка входа. Spring создаёт и связывает объекты, [com.example.accesscontrol.adapter.cli.CliApplicationRunner]
 * выполняет сценарий. Контекст закрывается внутри [SpringApplication.exit] (соединение с базой закрывается),
 * и только после этого процесс завершается кодом ответа.
 */
fun main(args: Array<String>) {
    val context = runApplication<AccessControlApplication>(*args)
    exitProcess(SpringApplication.exit(context))
}
