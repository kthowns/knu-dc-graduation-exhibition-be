package com.dc2026.exhibition.project.domain.model

import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.project.domain.exception.ProjectErrorCode
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class YouTubeVideo(val id: String) {
    val url: String get() = "https://www.youtube.com/watch?v=$id"
    val embedUrl: String get() = "https://www.youtube.com/embed/$id"

    companion object {
        fun parse(value: String): YouTubeVideo = parseOrNull(value)
            ?: throw BusinessException(ProjectErrorCode.INVALID_VIDEO_URL)

        fun parseOrNull(value: String): YouTubeVideo? = try {
            val uri = URI(value.trim())
            val path = uri.path.orEmpty().trimEnd('/')
            val host = uri.host?.lowercase()
            val id = when {
                uri.scheme !in setOf("https", "http") || uri.userInfo != null || uri.port != -1 -> null
                host == "youtu.be" -> path.removePrefix("/")
                host in setOf("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com") -> when {
                    path == "/watch" -> uri.rawQuery.orEmpty().split('&').firstOrNull { it.substringBefore('=') == "v" }
                        ?.substringAfter('=')?.let { URLDecoder.decode(it, StandardCharsets.UTF_8) }
                    path.startsWith("/embed/") -> path.removePrefix("/embed/")
                    path.startsWith("/shorts/") -> path.removePrefix("/shorts/")
                    path.startsWith("/live/") -> path.removePrefix("/live/")
                    else -> null
                }
                host in setOf("youtube-nocookie.com", "www.youtube-nocookie.com") && path.startsWith("/embed/") -> path.removePrefix("/embed/")
                else -> null
            }
            id?.takeIf { Regex("[A-Za-z0-9_-]{11}").matches(it) }?.let(::YouTubeVideo)
        } catch (_: IllegalArgumentException) { null } catch (_: java.net.URISyntaxException) { null }
    }
}
