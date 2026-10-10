package com.dc2026.exhibition.project

import com.dc2026.exhibition.project.domain.model.YouTubeVideo
import com.dc2026.exhibition.common.exception.BusinessException
import org.junit.jupiter.api.Test
import kotlin.test.*

class YouTubeVideoTests {
    private val id = "dQw4w9WgXcQ"
    @Test fun `supported YouTube links normalize to one canonical video and embed URL`() {
        for (url in listOf("https://youtu.be/$id?t=10", "https://www.youtube.com/watch?v=$id&list=abc",
            "https://m.youtube.com/watch?v=$id", "https://youtube.com/shorts/$id", "https://youtube.com/live/$id",
            "https://www.youtube.com/embed/$id", "https://www.youtube-nocookie.com/embed/$id")) {
            assertEquals("https://www.youtube.com/watch?v=$id", YouTubeVideo.parse(url).url)
            assertEquals("https://www.youtube.com/embed/$id", YouTubeVideo.parse(url).embedUrl)
        }
    }
    @Test fun `non YouTube spoofed hosts invalid ids and executable schemes are rejected`() {
        for (url in listOf("https://youtube.com.evil.example/watch?v=$id", "https://evil.example/$id",
            "javascript:alert(1)", "https://youtube.com/watch?v=invalid", "https://youtube.com/playlist?list=abc",
            "https://user@youtube.com/watch?v=$id", "https://youtube.com:8443/watch?v=$id", "not a url")) {
            assertNull(YouTubeVideo.parseOrNull(url))
            assertFailsWith<BusinessException> { YouTubeVideo.parse(url) }
        }
    }
}
