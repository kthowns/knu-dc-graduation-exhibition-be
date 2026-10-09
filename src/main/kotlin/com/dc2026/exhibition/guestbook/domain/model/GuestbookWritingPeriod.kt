package com.dc2026.exhibition.guestbook.domain.model

import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.guestbook.domain.exception.GuestbookErrorCode
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

object GuestbookWritingPeriod {
    private val zone = ZoneId.of("Asia/Seoul")
    val startsAt: Instant = LocalDateTime.of(2026, 11, 12, 0, 0).atZone(zone).toInstant()
    val endsAt: Instant = LocalDateTime.of(2026, 11, 25, 0, 0).atZone(zone).toInstant()

    fun requireOpen(now: Instant) {
        if (now !in startsAt..<endsAt) throw BusinessException(GuestbookErrorCode.WRITING_CLOSED)
    }
}
