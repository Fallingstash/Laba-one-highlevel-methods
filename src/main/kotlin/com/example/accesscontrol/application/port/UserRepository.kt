package com.example.accesscontrol.application.port

import com.example.accesscontrol.domain.UserAccount

interface UserRepository {
    /** null, если пользователя с таким логином нет. */
    fun findByLogin(login: String): UserAccount?
}
