package com.example.accesscontrol.adapter.cli

import com.example.accesscontrol.application.AccessRequest

sealed interface CliCommand {
    data object ShowHelp : CliCommand
    data class Check(val request: AccessRequest) : CliCommand
}
