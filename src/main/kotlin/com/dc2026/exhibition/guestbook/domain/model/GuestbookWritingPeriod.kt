package com.dc2026.exhibition.guestbook.domain.model

import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.guestbook.domain.exception.GuestbookErrorCode
import java.time.Instant

class GuestbookWritingPeriod(val startsAt: Instant, val endsAt: Instant) {
    init {
        require(startsAt < endsAt) { "Guestbook writing startsAt must be before endsAt" }
    }

    fun requireOpen(now: Instant) {
        if (now !in startsAt..<endsAt) throw BusinessException(GuestbookErrorCode.WRITING_CLOSED)
    }
}
