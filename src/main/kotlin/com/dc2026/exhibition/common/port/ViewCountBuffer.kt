package com.dc2026.exhibition.common.port

import java.util.UUID

enum class ViewTarget {
    PROJECT,
    DESIGNER
}

/**
 * 상세 조회 시 조회수 증가분을 비동기로 버퍼링하고, 주기적으로 DB에 일괄 반영하기 위한 포트.
 */
interface ViewCountBuffer {
    fun increment(target: ViewTarget, id: UUID)
    fun drain(target: ViewTarget): Map<UUID, Long>
    fun restore(target: ViewTarget, counts: Map<UUID, Long>)
}
