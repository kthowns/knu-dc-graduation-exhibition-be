package com.dc2026.exhibition.common

import org.junit.jupiter.api.Test
import org.testcontainers.postgresql.PostgreSQLContainer
import java.sql.DriverManager
import kotlin.test.assertEquals

class ImagePathMigrationTests {
    @Test fun `migration updates every local image reference and preserves other URLs`() {
        PostgreSQLContainer("postgres:17").use { database ->
            database.start()
            DriverManager.getConnection(database.jdbcUrl, database.username, database.password).use { connection ->
                connection.createStatement().use { statement ->
                    val columns = mapOf(
                        "designer_icons" to "url", "project_files" to "url",
                        "projects" to "thumbnail_url", "professors" to "profile_image_url",
                        "uploaded_files" to "url"
                    )
                    val urls = listOf(
                        "/images/active.png", "/images/deleted.png", "/api/images/current.png",
                        "https://example.com/images/external.png", "/images-other/file.png", null
                    )
                    columns.forEach { (table, column) ->
                        statement.execute("CREATE TABLE $table (id integer PRIMARY KEY, $column varchar(255), deleted_at timestamptz)")
                        connection.prepareStatement("INSERT INTO $table (id, $column, deleted_at) VALUES (?, ?, ?)").use { insert ->
                            urls.forEachIndexed { index, url ->
                                insert.setInt(1, index)
                                insert.setString(2, url)
                                insert.setTimestamp(3, if (index == 1) java.sql.Timestamp(0) else null)
                                insert.executeUpdate()
                            }
                        }
                    }
                    val sql = requireNotNull(javaClass.getResource(
                        "/db/migration/core/V20261028_01__MOVE_IMAGES_TO_API_PATH.sql"
                    )).readText()
                    repeat(2) {
                        statement.execute(sql)
                        columns.forEach { (table, column) ->
                            statement.executeQuery("SELECT $column FROM $table ORDER BY id").use { rows ->
                                val actual = buildList { while (rows.next()) add(rows.getString(1)) }
                                assertEquals(urls.map { if (it?.startsWith("/images/") == true) "/api$it" else it }, actual, table)
                            }
                        }
                    }
                }
            }
        }
    }
}
