package com.example.accesscontrol.infrastructure.jpa

import org.hibernate.Hibernate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

/**
 * Репозитории Spring Data JPA на H2 в памяти. Схему и данные создаёт Flyway (V1, V2, V3),
 * а Hibernate проверяет (validate), что сущности совпадают со схемой.
 */
@DataJpaTest
class JpaRepositoriesTest {

    @Autowired
    private lateinit var users: UserJpaRepository

    @Autowired
    private lateinit var resources: ResourceJpaRepository

    @Autowired
    private lateinit var permissions: PermissionJpaRepository

    // ---------- UserJpaRepository ----------

    @Test
    fun shouldFindUserByLogin() {
        val alice = users.findByLogin("alice")
        assertNotNull(alice)
        assertEquals("SHA-256", alice!!.algorithm)
        assertNotNull(alice.id)
        assertNotNull(alice.createdAt)
    }

    @Test
    fun shouldReturnNullWhenLoginIsUnknown() {
        assertNull(users.findByLogin("nobody"))
    }

    @Test
    fun shouldCheckExistenceOfLogin() {
        assertTrue(users.existsByLogin("bob"))
        assertFalse(users.existsByLogin("nobody"))
    }

    @Test
    fun shouldGenerateIdWhenUserIsSaved() {
        val saved = users.saveAndFlush(UserEntity("carol", "SHA-256", "00", "00"))
        assertNotNull(saved.id)
        assertEquals(3, users.count())
    }

    @Test
    fun shouldRejectDuplicateLoginOnSave() {
        assertThrows(DataIntegrityViolationException::class.java) {
            users.saveAndFlush(UserEntity("alice", "SHA-256", "00", "00"))
        }
    }

    // ---------- ResourceJpaRepository ----------

    @Test
    fun shouldFindResourceByPath() {
        assertEquals(20, resources.findByPath("A.B.C")!!.maxVolume)
    }

    @Test
    fun shouldReturnNullWhenPathIsUnknown() {
        assertNull(resources.findByPath("A.X"))
    }

    @Test
    fun shouldCheckExistenceOfPath() {
        assertTrue(resources.existsByPath("Docs.Reports"))
        assertFalse(resources.existsByPath("Docs.Other"))
    }

    @Test
    fun shouldFindChildrenByParentId() {
        val parent = resources.findByPath("A")!!
        val names = resources.findAllByParentId(parent.id!!).map { it.name }.toSet()
        assertEquals(setOf("B", "D"), names)
    }

    @Test
    fun shouldRejectResourceNameWithForbiddenCharacters() {
        assertThrows(DataIntegrityViolationException::class.java) {
            resources.saveAndFlush(ResourceEntity("a-b", "a-b", 1))
        }
    }

    @Test
    fun shouldSaveChildResourceWithParent() {
        val parent = resources.findByPath("A")!!
        val child = resources.saveAndFlush(ResourceEntity("E", "A.E", 10, parent))
        assertEquals(parent.id, child.parent!!.id)
    }

    // ---------- PermissionJpaRepository ----------

    @Test
    fun shouldFindPermissionsByUserId() {
        val alice = users.findByLogin("alice")!!
        val actions = permissions.findAllByUserId(alice.id!!).map { it.action }.toSet()
        assertEquals(setOf("READ", "WRITE"), actions)
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    fun shouldLoadResourceTogetherWithPermission() {
        val alice = users.findByLogin("alice")!!
        val rows = permissions.findAllByUserId(alice.id!!)
        // транзакции нет: если бы ресурс остался ленивым, чтение пути упало бы
        assertTrue(rows.all { Hibernate.isInitialized(it.resource) })
        assertEquals(setOf("A"), rows.map { it.resource.path }.toSet())
    }

    @Test
    fun shouldCheckExistenceOfPermission() {
        val bob = users.findByLogin("bob")!!
        val docs = resources.findByPath("Docs")!!
        assertTrue(permissions.existsByUserIdAndResourceIdAndAction(bob.id!!, docs.id!!, "EXECUTE"))
        assertFalse(permissions.existsByUserIdAndResourceIdAndAction(bob.id!!, docs.id!!, "READ"))
    }

    @Test
    fun shouldRejectSamePermissionTwice() {
        val alice = users.findByLogin("alice")!!
        val a = resources.findByPath("A")!!
        assertThrows(DataIntegrityViolationException::class.java) {
            permissions.saveAndFlush(PermissionEntity(alice, a, "READ"))
        }
    }

    @Test
    fun shouldRejectUnknownAction() {
        val alice = users.findByLogin("alice")!!
        val a = resources.findByPath("A")!!
        assertThrows(DataIntegrityViolationException::class.java) {
            permissions.saveAndFlush(PermissionEntity(alice, a, "DELETE"))
        }
    }

    @Test
    fun shouldDeletePermissionsWhenUserIsDeleted() {
        val bob = users.findByLogin("bob")!!
        users.delete(bob)
        users.flush()
        assertEquals(2, permissions.count())
    }
}
