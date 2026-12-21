package com.example.accesscontrol.infrastructure.jdbc

import com.example.accesscontrol.application.port.ResourceRepository
import com.example.accesscontrol.domain.Resource
import com.example.accesscontrol.domain.ResourcePath
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Repository

@Repository
class JdbcResourceRepository @Autowired constructor(private val database: Database) : ResourceRepository {

    override fun find(path: ResourcePath): Resource? = database.withConnection { connection ->
        connection.prepareStatement(FIND_RESOURCE).use { statement ->
            statement.setString(1, path.toString())
            statement.executeQuery().use { rows ->
                if (rows.next()) Resource(path, rows.getInt("max_volume")) else null
            }
        }
    }

    private companion object {
        const val FIND_RESOURCE = "SELECT max_volume FROM resources WHERE path = ?"
    }
}
