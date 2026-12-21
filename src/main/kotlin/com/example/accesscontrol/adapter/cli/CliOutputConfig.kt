package com.example.accesscontrol.adapter.cli

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.io.PrintStream

@Configuration
class CliOutputConfig {

    /** Поток вывода справки. destroyMethod пустой: Spring не должен закрывать System.out. */
    @Bean(destroyMethod = "")
    fun cliOutput(): PrintStream = System.out
}
