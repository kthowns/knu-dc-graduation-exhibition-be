package com.dc2026.exhibition.guestbook.infrastructure.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock

@Configuration
class GuestbookConfig {
    @Bean fun guestbookClock(): Clock = Clock.systemUTC()
}
