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
                    val columns = listOf(
                        "designer_icons" to "url", "project_files" to "url",
                        "projects" to "thumbnail_url", "projects" to "booth_image_url",
                        "professors" to "profile_image_url", "uploaded_files" to "url",
                        "common_images" to "url"
                    )
                    val urls = listOf(
                        "/images/active.png", "/images/deleted.png", "/api/images/current.png",
                        "https://example.com/api/images/external.png", "/images-other/file.png", null
                    )
                    columns.map { it.first }.distinct().forEach { table ->
                        val definitions = columns.filter { it.first == table }.joinToString { "${it.second} varchar(255)" }
                        statement.execute("CREATE TABLE $table (id integer PRIMARY KEY, $definitions, deleted_at timestamptz)")
                    }
                    columns.forEach { (table, column) ->
                        connection.prepareStatement("INSERT INTO $table (id, $column, deleted_at) VALUES (?, ?, ?) ON CONFLICT (id) DO UPDATE SET $column = excluded.$column").use { insert ->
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
                    statement.execute(sql)
                    val keysSql = requireNotNull(javaClass.getResource(
                        "/db/migration/core/V20261118_01__USE_IMAGE_FILE_KEYS.sql"
                    )).readText()
                    repeat(2) {
                        statement.execute(keysSql)
                        columns.forEach { (table, column) ->
                            statement.executeQuery("SELECT $column FROM $table ORDER BY id").use { rows ->
                                val actual = buildList { while (rows.next()) add(rows.getString(1)) }
                                val expected = urls.map { url ->
                                    val value = if (table != "common_images" && column != "booth_image_url") {
                                        url?.removePrefix("/images/")
                                    } else url
                                    value?.removePrefix("/api/images/")
                                }
                                assertEquals(expected, actual, "$table.$column")
                            }
                        }
                    }
                }
            }
        }
    }
}
