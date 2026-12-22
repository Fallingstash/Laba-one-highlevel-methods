package com.example.accesscontrol.infrastructure.jpa

import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.OneToMany
import jakarta.persistence.Table
import java.time.LocalDateTime

/** Строка таблицы users. Это модель хранения, а не доменный объект: в домен её переводит [JpaUserRepository]. */
@Entity
@Table(name = "users")
class UserEntity(
    @Column(name = "login", nullable = false, unique = true, length = 100)
    var login: String,

    @Column(name = "algorithm", nullable = false, length = 20)
    var algorithm: String,

    @Column(name = "salt_hex", nullable = false, length = 64)
    var saltHex: String,

    @Column(name = "hash_hex", nullable = false, length = 128)
    var hashHex: String
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: LocalDateTime = LocalDateTime.now()

    @OneToMany(mappedBy = "user", fetch = FetchType.LAZY, cascade = [CascadeType.ALL], orphanRemoval = true)
    var permissions: MutableSet<PermissionEntity> = mutableSetOf()
}
