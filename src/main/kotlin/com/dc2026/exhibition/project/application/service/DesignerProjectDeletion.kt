package com.dc2026.exhibition.project.application.service

import java.util.UUID

/** 프로젝트 도메인에서 하위 파일·해시태그 연결 삭제 담당 */
interface DesignerProjectDeletion {
    fun deleteByDesigner(designerId: UUID, deletedBy: UUID)
}
