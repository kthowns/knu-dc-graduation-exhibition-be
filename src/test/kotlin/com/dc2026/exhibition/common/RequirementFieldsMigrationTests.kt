package com.dc2026.exhibition.common

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.testcontainers.postgresql.PostgreSQLContainer
import java.sql.DriverManager
import java.sql.SQLException
import kotlin.test.*

class RequirementFieldsMigrationTests {
    @Test fun `existing data gains empty English name and nullable URLs and designer FK`() {
        PostgreSQLContainer("postgres:17").use { database ->
            database.start()
            fun migrate(target: String) = Flyway.configure().dataSource(database.jdbcUrl, database.username, database.password)
                .locations("classpath:db/migration/core").target(target).load().migrate()
            migrate("20261011.01")
            DriverManager.getConnection(database.jdbcUrl, database.username, database.password).use { connection ->
                connection.createStatement().use { statement ->
                    statement.executeUpdate("""insert into designers (id,name,description,major_type) values
                        ('00000000-0000-0000-0000-000000000001','existing','intro','VISUAL')""")
                    statement.executeUpdate("""insert into projects (id,designer_id,title,type,content,views) values
                        ('00000000-0000-0000-0000-000000000002','00000000-0000-0000-0000-000000000001','existing','VISUAL','body',0)""")
                    statement.executeUpdate("""insert into users (id,username,password,role) values
                        ('00000000-0000-0000-0000-000000000003','existing','hash','ADMIN')""")
                }
            }
            migrate("latest")
            DriverManager.getConnection(database.jdbcUrl, database.username, database.password).use { connection ->
                connection.createStatement().use { statement ->
                    statement.executeQuery("select english_name from designers").use { rows ->
                        assertTrue(rows.next()); assertEquals("", rows.getString(1))
                    }
                    statement.executeQuery("select thumbnail_url, url from projects").use { rows ->
                        assertTrue(rows.next()); assertNull(rows.getString(1)); assertNull(rows.getString(2))
                    }
                    statement.executeQuery("select designer_id from users").use { rows ->
                        assertTrue(rows.next()); assertNull(rows.getObject(1))
                    }
                    assertFailsWith<SQLException> { statement.executeUpdate("update designers set english_name = null") }
                    assertFailsWith<SQLException> {
                        statement.executeUpdate("update users set designer_id = '00000000-0000-0000-0000-000000000099'")
                    }
                    assertEquals(1, statement.executeUpdate("update users set designer_id = '00000000-0000-0000-0000-000000000001'"))
                }
            }
        }
    }
}
