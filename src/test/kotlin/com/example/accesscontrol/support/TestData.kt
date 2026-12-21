package com.example.accesscontrol.support

import com.example.accesscontrol.domain.Credentials
import com.example.accesscontrol.domain.Grant
import com.example.accesscontrol.domain.ResourcePath
import com.example.accesscontrol.domain.UserAccount

/** Путь для тестов: падает сразу, если в тесте опечатка в формате пути. */
fun path(raw: String): ResourcePath = ResourcePath.parse(raw) ?: error("Неверный путь в тесте: $raw")

/** Пользователь с «хэшем» вида hash:<пароль> (его понимает FakePasswordHasher). */
fun fakeUser(login: String, password: String, vararg grants: Grant) =
    UserAccount(login, Credentials("fake", "", "hash:$password"), grants.toList())
