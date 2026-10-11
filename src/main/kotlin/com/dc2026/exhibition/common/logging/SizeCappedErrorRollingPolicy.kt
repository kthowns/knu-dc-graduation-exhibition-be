package com.dc2026.exhibition.common.logging

import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy
import ch.qos.logback.core.util.FileSize
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.time.Instant
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

// Logback disables totalSizeCap when maxHistory is zero. Retain archives by size only.
class SizeCappedErrorRollingPolicy : SizeAndTimeBasedRollingPolicy<ILoggingEvent>() {
    var logDirectory: String = "./logs"
    var maxTotalSize: FileSize = FileSize.valueOf("1GB")
    private var cleanupTask: ScheduledFuture<*>? = null
    private val archiveName = Regex("error\\.(\\d{4}-\\d{2}-\\d{2})\\.(\\d+)\\.log\\.gz")

    override fun start() {
        super.start()
        if (isStarted) cleanupTask = context.scheduledExecutorService.scheduleWithFixedDelay({
            try { cleanArchives() } catch (e: Exception) { addWarn("Error log archive cleanup failed", e) }
        }, 0, 1, TimeUnit.MINUTES)
    }

    override fun stop() {
        cleanupTask?.cancel(false)
        super.stop()
    }

    internal fun cleanArchives(now: Instant = Instant.now()) {
        val directory = Path.of(logDirectory).toAbsolutePath().normalize()
        if (!Files.isDirectory(directory, NOFOLLOW_LINKS)) return
        val archives = Files.list(directory).use { paths ->
            paths.filter { archiveName.matches(it.fileName.toString()) && Files.isRegularFile(it, NOFOLLOW_LINKS) }
                .toList()
        }
        val active = directory.resolve("error.log")
        var total = archives.sumOf { Files.size(it) } +
            if (Files.isRegularFile(active, NOFOLLOW_LINKS)) Files.size(active) else 0L
        val oldestFirst = archives.sortedWith(compareBy<Path> {
            archiveName.matchEntire(it.fileName.toString())!!.groupValues[1]
        }.thenBy { archiveName.matchEntire(it.fileName.toString())!!.groupValues[2].toLong() })
        for (archive in oldestFirst) {
            if (total <= maxTotalSize.size) break
            // Compression is asynchronous. Leave recently written archives until the next check.
            if (Files.getLastModifiedTime(archive, NOFOLLOW_LINKS).toInstant().isAfter(now.minusSeconds(60))) continue
            val size = Files.size(archive)
            if (Files.deleteIfExists(archive)) total -= size
        }
    }
}
