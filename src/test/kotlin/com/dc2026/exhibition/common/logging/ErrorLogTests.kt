package com.dc2026.exhibition.common.logging

import ch.qos.logback.classic.LoggerContext
import ch.qos.logback.core.util.FileSize
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import java.time.Instant
import kotlin.test.*

class ErrorLogTests {
    @TempDir lateinit var directory: Path
    private val now = Instant.parse("2026-10-12T00:00:00Z")
    private fun file(name: String, size: Int, recent: Boolean = false): Path = directory.resolve(name).also {
        Files.write(it, ByteArray(size))
        Files.setLastModifiedTime(it, FileTime.from(if (recent) now else now.minusSeconds(120)))
    }
    private fun clean(cap: Long) = SizeCappedErrorRollingPolicy().apply {
        logDirectory = directory.toString()
        maxTotalSize = FileSize(cap)
    }.cleanArchives(now)

    @Test fun `oldest archives are removed by numeric index counting the active file`() {
        val active = file("error.log", 5)
        val older = file("error.2026-10-11.9.log.gz", 8)
        val newer = file("error.2026-10-11.10.log.gz", 8)
        val unrelated = file("other.log.gz", 100)
        clean(13)
        assertFalse(Files.exists(older))
        assertTrue(Files.exists(newer))
        assertTrue(Files.exists(active))
        assertTrue(Files.exists(unrelated))
    }

    @Test fun `archives have no age expiration and recent compression is left alone`() {
        val old = file("error.2000-01-01.0.log.gz", 4)
        clean(100)
        assertTrue(Files.exists(old))
        val recent = file("error.2026-10-12.0.log.gz", 8, recent = true)
        val active = file("error.log", 5)
        clean(5)
        assertFalse(Files.exists(old))
        assertTrue(Files.exists(recent))
        assertTrue(Files.exists(active))
    }

    @Test fun `runtime XML starts ERROR appender and records ERROR with stack trace but not WARN`() {
        val environment = org.springframework.core.env.StandardEnvironment().apply {
            setActiveProfiles("prod")
            propertySources.addFirst(org.springframework.core.env.MapPropertySource("errorLogTest",
                mapOf("logging.file.path" to directory.toString())))
        }
        val system = org.springframework.boot.logging.logback.LogbackLoggingSystem(javaClass.classLoader)
        system.beforeInitialize()
        system.initialize(org.springframework.boot.logging.LoggingInitializationContext(environment), "classpath:logback-spring.xml", null)
        val context = org.slf4j.LoggerFactory.getILoggerFactory() as LoggerContext
        try {
            assertTrue(context.statusManager.copyOfStatusList.none { it.level == ch.qos.logback.core.status.Status.ERROR },
                context.statusManager.copyOfStatusList.toString())
            val logger = context.getLogger("error-log-test")
            logger.warn("warn-only")
            logger.error("error-message", IllegalStateException("test-stack-trace"))
            val content = Files.readString(directory.resolve("error.log"))
            assertTrue(content.contains("error-message"))
            assertTrue(content.contains("test-stack-trace"))
            assertFalse(content.contains("warn-only"))
            val appender = context.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME).getAppender("ERROR_FILE")
                as ch.qos.logback.core.rolling.RollingFileAppender<*>
            assertEquals(0, (appender.rollingPolicy as SizeCappedErrorRollingPolicy).maxHistory)
        } finally { system.cleanUp(); context.stop() }
    }
}
