package com.dc2026.exhibition.project

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.testcontainers.postgresql.PostgreSQLContainer
import java.sql.DriverManager
import java.util.UUID
import kotlin.test.*

class HashtagUsageMigrationTests {
    @Test fun `backfill counts only visible links and preserves tag records and audit data`() {
        PostgreSQLContainer("postgres:17").use { db ->
            db.start()
            fun migrate(target: String) = Flyway.configure().dataSource(db.jdbcUrl, db.username, db.password)
                .locations("classpath:db/migration/core").target(target).load().migrate()
            migrate("20261101.01")
            DriverManager.getConnection(db.jdbcUrl, db.username, db.password).use { connection ->
                connection.createStatement().use { statement ->
                    val owner = UUID.randomUUID()
                    val deletedOwner = UUID.randomUUID()
                    val visibleProjects = listOf(UUID.randomUUID(), UUID.randomUUID())
                    val deletedProject = UUID.randomUUID()
                    val hiddenProject = UUID.randomUUID()
                    val tags = (0..4).map { UUID.randomUUID() }
                    statement.executeUpdate("""insert into designers (id,name,description,major_type,deleted_at) values
                        ('$owner','활성','소개','VISUAL',null),
                        ('$deletedOwner','삭제','소개','VISUAL','2025-01-01')""")
                    for (id in visibleProjects + deletedProject + hiddenProject) {
                        val designer = if (id == hiddenProject) deletedOwner else owner
                        val deleted = if (id == deletedProject) "'2025-01-01'" else "null"
                        statement.executeUpdate("""insert into projects (id,designer_id,title,type,content,views,deleted_at)
                            values ('$id','$designer','$id','VISUAL','본문',0,$deleted)""")
                    }
                    tags.forEachIndexed { index, id ->
                        val deleted = if (index == 1) "'2025-01-01'" else "null"
                        statement.executeUpdate("""insert into hashtags (id,name,usage_count,created_by,updated_by,deleted_at)
                            values ('$id','태그$index',777,'$owner','$owner',$deleted)""")
                    }
                    fun link(project: UUID, tag: UUID, deleted: Boolean = false) {
                        statement.executeUpdate("""insert into project_hashtags (id,project_id,hashtag_id,deleted_at)
                            values (gen_random_uuid(),'$project','$tag',${if (deleted) "'2025-01-01'" else "null"})""")
                    }
                    (visibleProjects + deletedProject + hiddenProject).forEach { link(it, tags[0]) }
                    link(visibleProjects.first(), tags[0], deleted = true)
                    link(visibleProjects.first(), tags[1])
                    // tags[2]는 연결이 없고 tags[3]과 tags[4]는 숨겨진 작품에만 연결되어 있음
                    link(deletedProject, tags[3])
                    link(hiddenProject, tags[4])
                    fun snapshot(): String = statement.executeQuery("""select jsonb_agg(to_jsonb(h) - 'usage_count' order by id)::text from hashtags h""").use {
                        assertTrue(it.next()); it.getString(1)
                    }
                    val before = snapshot()
                    migrate("20261101.02")
                    assertEquals(before, snapshot())
                    tags.forEachIndexed { index, id ->
                        statement.executeQuery("select usage_count from hashtags where id='$id'").use {
                            assertTrue(it.next()); assertEquals(if (index == 0) 2L else 0L, it.getLong(1))
                        }
                    }
                    migrate("20261102.01")
                    assertEquals(before, snapshot())
                    tags.forEachIndexed { index, id ->
                        statement.executeQuery("select usage_count from hashtags where id='$id'").use {
                            assertTrue(it.next()); assertEquals(if (index == 0) 1L else 0L, it.getLong(1))
                        }
                    }
                    statement.executeUpdate("insert into hashtags(id,name) values(gen_random_uuid(),'신규')")
                    statement.executeQuery("select usage_count from hashtags where name='신규'").use {
                        assertTrue(it.next()); assertEquals(0L, it.getLong(1))
                    }
                }
            }
        }
    }
}
