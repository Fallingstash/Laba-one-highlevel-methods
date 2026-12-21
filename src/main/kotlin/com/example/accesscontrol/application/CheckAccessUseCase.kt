package com.example.accesscontrol.application

import com.example.accesscontrol.application.port.PasswordHasher
import com.example.accesscontrol.application.port.ResourceRepository
import com.example.accesscontrol.application.port.StorageException
import com.example.accesscontrol.application.port.UserRepository
import com.example.accesscontrol.domain.Action
import com.example.accesscontrol.domain.PermissionPolicy
import com.example.accesscontrol.domain.ResourcePath
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Service

/** Сценарий «можно ли пользователю выполнить действие над ресурсом в заданном объёме». */
@Service
class CheckAccessUseCase @Autowired constructor(
    private val users: UserRepository,
    private val resources: ResourceRepository,
    private val hasher: PasswordHasher
) {
    fun check(request: AccessRequest): AccessResult {
        // пароль в журнал не попадает; значения очищаются от переводов строк (защита журнала от подделки)
        log.info(
            "Проверка доступа: login={}, action={}, resource={}, volume={}",
            clean(request.login), clean(request.action), clean(request.resource), clean(request.volume)
        )
        val result = try {
            evaluate(request)
        } catch (e: StorageException) {
            log.error("Сбой хранилища ({}): {}", e.kind, e.message, e)
            AccessResult.StorageFailure(e.kind)
        }
        log.info("Результат проверки: {}", result)
        return result
    }

    private fun evaluate(request: AccessRequest): AccessResult {
        val user = users.findByLogin(request.login) ?: return deny(DenyReason.UNKNOWN_LOGIN)
        if (!hasher.verify(request.password, user.credentials)) return deny(DenyReason.WRONG_PASSWORD)

        val action = ACTIONS[request.action] ?: return deny(DenyReason.UNKNOWN_ACTION)
        val path = ResourcePath.parse(request.resource) ?: return deny(DenyReason.INVALID_FORMAT)
        val volume = request.volume.toIntOrNull()?.takeIf { it >= 0 }
            ?: return deny(DenyReason.INVALID_FORMAT)

        val resource = resources.find(path) ?: return deny(DenyReason.RESOURCE_NOT_FOUND)
        if (!PermissionPolicy.isAllowed(user.grants, path, action)) return deny(DenyReason.ACCESS_DENIED)
        if (volume > resource.maxVolume) return deny(DenyReason.VOLUME_EXCEEDED)

        return AccessResult.Granted
    }

    private fun deny(reason: DenyReason) = AccessResult.Denied(reason)

    private fun clean(value: String) = value.replace(LINE_BREAKS, "_")

    private companion object {
        val log = LoggerFactory.getLogger(CheckAccessUseCase::class.java)
        val LINE_BREAKS = Regex("[\\r\\n]")

        val ACTIONS = mapOf(
            "read" to Action.READ,
            "write" to Action.WRITE,
            "execute" to Action.EXECUTE
        )
    }
}
