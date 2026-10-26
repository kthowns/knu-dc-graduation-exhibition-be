package com.dc2026.exhibition.professor

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.testcontainers.postgresql.PostgreSQLContainer
import java.sql.DriverManager
import kotlin.test.*

class ProfessorTextMajorsMigrationTests {
    @Test fun `migration preserves all legacy majors and unrelated data`() {
        PostgreSQLContainer("postgres:17").use { db ->
            db.start()
            fun migrate(target: String) = Flyway.configure().dataSource(db.jdbcUrl, db.username, db.password)
                .locations("classpath:db/migration/core").target(target).load().migrate()
            migrate("20261014.01")
            DriverManager.getConnection(db.jdbcUrl, db.username, db.password).use { c ->
                c.createStatement().use { s ->
                    s.executeUpdate("""INSERT INTO professors (id, name, campus, lab_address, priority, major_type, deleted_at)
                        VALUES ('00000000-0000-0000-0000-000000000001','visual','campus','lab',1,'VISUAL',null),
                        ('00000000-0000-0000-0000-000000000002','industry','campus','lab',2,'INDUSTRY',null),
                        ('00000000-0000-0000-0000-000000000003','ds','campus','lab',3,'DS','2025-01-01'),
                        ('00000000-0000-0000-0000-000000000004','unassigned','campus','lab',4,null,null)""")
                    s.executeUpdate("""INSERT INTO professor_contacts (id, professor_id, type, value)
                        VALUES ('00000000-0000-0000-0000-000000000005',
                        '00000000-0000-0000-0000-000000000001','EMAIL','professor@example.com')""")
                }
            }
            migrate("latest")
            DriverManager.getConnection(db.jdbcUrl, db.username, db.password).use { c ->
                c.createStatement().use { s ->
                    s.executeQuery("SELECT primary_major, secondary_major, campus, lab_address, deleted_at FROM professors ORDER BY priority").use { r ->
                        for (major in listOf("시각디자인", "산업디자인", "DS", null)) {
                            assertTrue(r.next())
                            assertEquals(major, r.getString(1))
                            assertNull(r.getString(2))
                            assertEquals("campus", r.getString(3))
                            assertEquals("lab", r.getString(4))
                            if (major == "DS") assertNotNull(r.getTimestamp(5))
                        }
                        assertFalse(r.next())
                    }
                    s.executeQuery("SELECT character_maximum_length FROM information_schema.columns WHERE table_name='professors' AND column_name IN ('primary_major','secondary_major')").use { r ->
                        repeat(2) { assertTrue(r.next()); assertEquals(64, r.getInt(1)) }
                        assertFalse(r.next())
                    }
                    s.executeQuery("SELECT count(*) FROM information_schema.columns WHERE table_schema='public' AND table_name='professors' AND column_name='major_type'").use { r ->
                        assertTrue(r.next())
                        assertEquals(0, r.getInt(1))
                    }
                    s.executeQuery("""SELECT p.id, p.priority, c.id, c.type, c.value
                        FROM professors p JOIN professor_contacts c ON c.professor_id=p.id""").use { r ->
                        assertTrue(r.next())
                        assertEquals("00000000-0000-0000-0000-000000000001", r.getString(1))
                        assertEquals(1L, r.getLong(2))
                        assertEquals("00000000-0000-0000-0000-000000000005", r.getString(3))
                        assertEquals("EMAIL", r.getString(4))
                        assertEquals("professor@example.com", r.getString(5))
                        assertFalse(r.next())
                    }
                }
            }
        }
    }
}
