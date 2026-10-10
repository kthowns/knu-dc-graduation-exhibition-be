package com.dc2026.exhibition.professor

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.testcontainers.postgresql.PostgreSQLContainer
import java.sql.DriverManager
import kotlin.test.assertEquals

class ProfessorPriorityMigrationTests {
    @Test fun `existing active professors retain previous newest first order after priority backfill`() {
        PostgreSQLContainer("postgres:17").use { database ->
            database.start()
            fun migration(target: String) = Flyway.configure().dataSource(database.jdbcUrl, database.username, database.password)
                .locations("classpath:db/migration/core").target(target).load().migrate()
            migration("20261009.03")
            DriverManager.getConnection(database.jdbcUrl, database.username, database.password).use { connection ->
                connection.createStatement().use { statement ->
                    statement.executeUpdate("""insert into professors (id,name,campus,lab_address,created_at,deleted_at) values
                        ('00000000-0000-0000-0000-000000000001','older','campus','lab','2020-01-01',null),
                        ('00000000-0000-0000-0000-000000000002','newer','campus','lab','2021-01-01',null),
                        ('00000000-0000-0000-0000-000000000003','deleted','campus','lab','2022-01-01','2023-01-01')""")
                }
            }
            migration("latest")
            DriverManager.getConnection(database.jdbcUrl, database.username, database.password).use { connection ->
                connection.createStatement().use { statement ->
                    statement.executeQuery("select name,priority from professors order by priority").use { result ->
                        val rows = mutableListOf<Pair<String, Long>>()
                        while (result.next()) rows.add(result.getString(1) to result.getLong(2))
                        assertEquals(listOf("newer" to 1L, "older" to 2L, "deleted" to 3L), rows)
                    }
                    statement.executeQuery("select count(*) from professors where profile_image_url is null").use { result ->
                        result.next()
                        assertEquals(3, result.getInt(1))
                    }
                }
            }
        }
    }
}
