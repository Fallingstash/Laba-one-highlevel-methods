package com.example.accesscontrol.infrastructure.jpa

import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository

/** Репозитории Spring Data JPA: реализации генерирует Spring по именам методов. */
interface UserJpaRepository : JpaRepository<UserEntity, Long> {
    fun findByLogin(login: String): UserEntity?

    fun existsByLogin(login: String): Boolean
}

interface ResourceJpaRepository : JpaRepository<ResourceEntity, Long> {
    fun findByPath(path: String): ResourceEntity?

    fun existsByPath(path: String): Boolean

    fun findAllByParentId(parentId: Long): List<ResourceEntity>
}

interface PermissionJpaRepository : JpaRepository<PermissionEntity, Long> {
    /** Ресурс подгружается сразу: адаптер читает путь вне транзакции, а связь ленивая. */
    @EntityGraph(attributePaths = ["resource"])
    fun findAllByUserId(userId: Long): List<PermissionEntity>

    fun existsByUserIdAndResourceIdAndAction(userId: Long, resourceId: Long, action: String): Boolean
}
