package com.example.accesscontrol.infrastructure.jpa

import com.example.accesscontrol.application.port.StorageException
import com.example.accesscontrol.application.port.StorageFailureKind
import com.example.accesscontrol.application.port.UserRepository
import com.example.accesscontrol.infrastructure.StorageFailureTranslator
import com.example.accesscontrol.domain.Action
import com.example.accesscontrol.domain.Credentials
import com.example.accesscontrol.domain.Grant
import com.example.accesscontrol.domain.ResourcePath
import com.example.accesscontrol.domain.UserAccount
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Lazy
import org.springframework.stereotype.Repository

/**
 * Реализация порта [UserRepository] через Spring Data JPA (access.storage=jpa, по умолчанию).
 * Репозитории Spring Data внедряются лениво (@Lazy): подключение к базе и миграции Flyway запускаются
 * при первом запросе, поэтому справка работает без базы, а сбои попадают в [StorageFailureTranslator].
 */
@Repository
@ConditionalOnProperty(prefix = "access", name = ["storage"], havingValue = "jpa", matchIfMissing = true)
class JpaUserRepository @Autowired constructor(
    @Lazy private val users: UserJpaRepository,
    @Lazy private val permissions: PermissionJpaRepository
) : UserRepository {

    override fun findByLogin(login: String): UserAccount? = StorageFailureTranslator.translate {
        val user = users.findByLogin(login) ?: return@translate null
        val userId = requireNotNull(user.id) { "У сохранённого пользователя нет id" }
        UserAccount(user.login, toCredentials(user), toGrants(permissions.findAllByUserId(userId)))
    }

    private fun toCredentials(user: UserEntity) = Credentials(user.algorithm, user.saltHex, user.hashHex)

    private fun toGrants(rows: List<PermissionEntity>): List<Grant> {
        val actionsByPath = LinkedHashMap<String, MutableSet<Action>>()
        rows.sortedWith(compareBy({ it.resource.path }, { it.action })).forEach { row ->
            actionsByPath.getOrPut(row.resource.path) { mutableSetOf() }.add(toAction(row.action))
        }
        return actionsByPath.map { (path, actions) -> Grant(toPath(path), actions) }
    }

    // Некорректные данные в БД считаем ошибкой запроса, а не падением программы
    private fun toAction(raw: String): Action =
        Action.values().firstOrNull { it.name == raw }
            ?: throw StorageException(StorageFailureKind.QUERY, "Неизвестное действие в базе: $raw")

    private fun toPath(raw: String): ResourcePath =
        ResourcePath.parse(raw)
            ?: throw StorageException(StorageFailureKind.QUERY, "Некорректный путь ресурса в базе: $raw")
}
