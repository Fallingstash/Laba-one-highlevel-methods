package com.example.accesscontrol.infrastructure.jpa

import com.example.accesscontrol.domain.Action
import com.example.accesscontrol.domain.ResourcePath
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.context.annotation.Import

/** Адаптеры портов application.port поверх Spring Data JPA: перевод сущностей в доменные объекты. */
@DataJpaTest
@Import(JpaUserRepository::class, JpaResourceRepository::class)
class JpaAdaptersTest {

    @Autowired
    private lateinit var userRepository: JpaUserRepository

    @Autowired
    private lateinit var resourceRepository: JpaResourceRepository

    private fun path(raw: String) = ResourcePath.parse(raw)!!

    @Test
    fun shouldReturnNullWhenUserDoesNotExist() {
        assertNull(userRepository.findByLogin("nobody"))
    }

    @Test
    fun shouldMapCredentials() {
        val alice = userRepository.findByLogin("alice")!!
        assertEquals("alice", alice.login)
        assertEquals("SHA-256", alice.credentials.algorithm)
        assertEquals("5cc8c530ea93bb53907ded1882305b8b", alice.credentials.saltHex)
    }

    @Test
    fun shouldGroupActionsOfOneResourceIntoOneGrant() {
        val grants = userRepository.findByLogin("alice")!!.grants
        assertEquals(1, grants.size)
        assertEquals("A", grants[0].path.toString())
        assertEquals(setOf(Action.READ, Action.WRITE), grants[0].actions)
    }

    @Test
    fun shouldReturnGrantsOrderedByPath() {
        val grants = userRepository.findByLogin("bob")!!.grants
        assertEquals(listOf("A.B", "Docs"), grants.map { it.path.toString() })
        assertEquals(setOf(Action.READ), grants[0].actions)
        assertEquals(setOf(Action.EXECUTE), grants[1].actions)
    }

    @Test
    fun shouldFindResourceWithMaximumVolume() {
        val resource = resourceRepository.find(path("A.B.C"))
        assertNotNull(resource)
        assertEquals(20, resource!!.maxVolume)
        assertEquals("A.B.C", resource.path.toString())
    }

    @Test
    fun shouldReturnNullWhenResourceDoesNotExist() {
        assertNull(resourceRepository.find(path("A.X")))
    }

    @Test
    fun shouldNotMixUpPathsWithCommonPrefix() {
        assertNull(resourceRepository.find(path("A.BX")))
    }
}
