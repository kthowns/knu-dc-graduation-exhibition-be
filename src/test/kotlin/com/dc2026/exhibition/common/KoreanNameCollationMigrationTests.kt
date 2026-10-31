package com.dc2026.exhibition.common

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.testcontainers.postgresql.PostgreSQLContainer
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException
import java.util.UUID
import kotlin.test.*

class KoreanNameCollationMigrationTests {
    @Test fun `migration changes only six collations and preserves existing rows and unique indexes`() {
        PostgreSQLContainer("postgres:17")
            .withEnv("POSTGRES_INITDB_ARGS", "--encoding=UTF8 --locale=en_US.utf8").use { db ->
                db.start()
                fun migrate(target: String) = Flyway.configure().dataSource(db.jdbcUrl, db.username, db.password)
                    .locations("classpath:db/migration/core").target(target).load().migrate()
                migrate("20261030.01")
                DriverManager.getConnection(db.jdbcUrl, db.username, db.password).use { connection ->
                    val ownerId = UUID.randomUUID()
                    val teamId = UUID.randomUUID()
                    val names = listOf("나", "가나", "가2", "가가", "가1")
                    val columns = linkedMapOf("designers" to "name", "projects" to "title", "hashtags" to "name",
                        "committees" to "name", "professors" to "name", "committee_teams" to "name")
                    connection.createStatement().use { statement ->
                        statement.executeUpdate("""insert into designers (id,name,description,major_type)
                            values ('$ownerId','기존 디자이너','소개 보존','VISUAL')""")
                        statement.executeUpdate("insert into committee_teams (id,name) values ('$teamId','기존 팀')")
                        for ((index, name) in names.withIndex()) {
                            statement.executeUpdate("""insert into designers (id,name,description,major_type)
                                values (gen_random_uuid(),'$name','소개','VISUAL')""")
                            statement.executeUpdate("""insert into projects (id,designer_id,title,type,content,views)
                                values (gen_random_uuid(),'$ownerId','$name','VISUAL','본문 보존',42)""")
                            statement.executeUpdate("insert into hashtags (id,name) values (gen_random_uuid(),'$name')")
                            statement.executeUpdate("insert into committee_teams (id,name) values (gen_random_uuid(),'$name')")
                            statement.executeUpdate("""insert into committees (id,committee_team_id,name,type)
                                values (gen_random_uuid(),'$teamId','$name','MEMBER')""")
                            statement.executeUpdate("""insert into professors (id,name,campus,lab_address,priority,primary_major,secondary_major)
                                values (gen_random_uuid(),'$name','캠퍼스 보존','주소 보존',${index + 1},'주전공 보존','부전공 보존')""")
                        }
                        // Include soft-deleted data and a real FK link in the preservation check.
                        for ((table, column) in columns) {
                            statement.executeUpdate("update $table set deleted_at = '2025-01-01T00:00:00Z' where $column = '나'")
                        }
                        statement.executeUpdate("""insert into project_hashtags (id,project_id,hashtag_id)
                            select gen_random_uuid(),p.id,h.id from projects p cross join hashtags h
                            where p.title='가1' and h.name='가1'""")
                    }
                    val tables = columns.keys + "project_hashtags"
                    val beforeRows = tables.associateWith { rows(connection, it) }
                    val beforeColumns = columnDefinitions(connection)
                    val localeQuery = "select datcollate from pg_database where datname = current_database()"
                    val beforeLocale = scalar(connection, localeQuery)
                    migrate("20261101.01")
                    assertEquals(beforeLocale, scalar(connection, localeQuery))
                    assertEquals(beforeRows, tables.associateWith { rows(connection, it) })
                    val afterColumns = columnDefinitions(connection)
                    assertEquals(beforeColumns.keys, afterColumns.keys)
                    val targets = columns.map { (table, column) -> "$table.$column" }.toSet()
                    for ((column, definition) in beforeColumns) {
                        val expected = if (column in targets) definition.dropLast(1) + "C" else definition
                        assertEquals(expected, afterColumns[column], column)
                    }
                    connection.createStatement().use { statement ->
                        val expected = listOf("가1", "가2", "가가", "가나", "나")
                        for ((table, column) in columns) {
                            statement.executeQuery("select $column from $table where $column in ('나','가나','가2','가가','가1') order by $column asc").use { result ->
                                val actual = buildList { while (result.next()) add(result.getString(1)) }
                                assertEquals(expected, actual, table)
                            }
                        }
                        // ALTER COLUMN must preserve the existing active-row uniqueness rules.
                        for (table in listOf("designers", "projects", "hashtags", "committees", "committee_teams")) {
                            val error = assertFailsWith<SQLException> {
                                statement.executeUpdate("""insert into $table
                                    select (jsonb_populate_record(null::$table, to_jsonb(t) || jsonb_build_object('id',gen_random_uuid()))).*
                                    from $table t where deleted_at is null limit 1""")
                            }
                            assertEquals("23505", error.sqlState, table)
                        }
                    }
                }
            }
    }

    private fun rows(connection: Connection, table: String): String =
        scalar(connection, "select coalesce(jsonb_agg(to_jsonb(t) order by id),'[]'::jsonb)::text from $table t")

    private fun scalar(connection: Connection, sql: String): String = connection.createStatement().use { statement ->
        statement.executeQuery(sql).use { result -> assertTrue(result.next()); result.getString(1) }
    }

    private fun columnDefinitions(connection: Connection): Map<String, List<String?>> = connection.createStatement().use { statement ->
        statement.executeQuery("""select table_name,column_name,data_type,character_maximum_length,is_nullable,column_default,collation_name
            from information_schema.columns where table_schema='public' and table_name <> 'flyway_schema_history'""").use { result ->
            buildMap { while (result.next()) put("${result.getString(1)}.${result.getString(2)}", (3..7).map { result.getString(it) }) }
        }
    }
}
