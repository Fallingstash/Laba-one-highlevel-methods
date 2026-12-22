package com.example.accesscontrol.infrastructure.jpa

import com.example.accesscontrol.application.port.ResourceRepository
import com.example.accesscontrol.infrastructure.StorageFailureTranslator
import com.example.accesscontrol.domain.Resource
import com.example.accesscontrol.domain.ResourcePath
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Lazy
import org.springframework.stereotype.Repository

/** Реализация порта [ResourceRepository] через Spring Data JPA (access.storage=jpa, по умолчанию). */
@Repository
@ConditionalOnProperty(prefix = "access", name = ["storage"], havingValue = "jpa", matchIfMissing = true)
class JpaResourceRepository @Autowired constructor(
    @Lazy private val resources: ResourceJpaRepository
) : ResourceRepository {

    override fun find(path: ResourcePath): Resource? = StorageFailureTranslator.translate {
        resources.findByPath(path.toString())?.let { Resource(path, it.maxVolume) }
    }
}
