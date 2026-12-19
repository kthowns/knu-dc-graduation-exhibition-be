package com.dc2026.exhibition.common.event

import com.dc2026.exhibition.common.port.ViewTarget
import java.util.UUID

data class ViewRecordedEvent(
    val target: ViewTarget,
    val id: UUID
)
