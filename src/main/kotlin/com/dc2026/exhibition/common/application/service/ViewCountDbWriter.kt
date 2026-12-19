package com.dc2026.exhibition.common.application.service

import com.dc2026.exhibition.common.port.ViewTarget
import com.dc2026.exhibition.designer.application.repository.DesignerRepository
import com.dc2026.exhibition.project.application.repository.ProjectRepository
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * 단일 트랜잭션으로 조회수 증가분을 DB에 일괄 반영한다.
 */
@Component
class ViewCountDbWriter(
    private val projects: ProjectRepository,
    private val designers: DesignerRepository
) {
    @Transactional
    fun apply(target: ViewTarget, counts: Map<UUID, Long>) {
        for ((id, delta) in counts) {
            if (delta <= 0L) continue
            when (target) {
                ViewTarget.PROJECT -> projects.incrementViews(id, delta)
                ViewTarget.DESIGNER -> designers.incrementViews(id, delta)
            }
        }
    }
}
