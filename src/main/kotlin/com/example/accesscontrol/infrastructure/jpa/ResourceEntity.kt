package com.example.accesscontrol.infrastructure.jpa

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.Table
import java.time.LocalDateTime

/** Строка таблицы resources (дерево: родитель и потомки). */
@Entity
@Table(name = "resources")
class ResourceEntity(
    @Column(name = "name", nullable = false, length = 20)
    var name: String,

    @Column(name = "path", nullable = false, unique = true, length = 500)
    var path: String,

    @Column(name = "max_volume", nullable = false)
    var maxVolume: Int,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    var parent: ResourceEntity? = null
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: LocalDateTime = LocalDateTime.now()

    @OneToMany(mappedBy = "parent", fetch = FetchType.LAZY)
    var children: MutableSet<ResourceEntity> = mutableSetOf()
}
