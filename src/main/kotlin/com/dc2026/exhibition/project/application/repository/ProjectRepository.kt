package com.dc2026.exhibition.project.application.repository

import com.dc2026.exhibition.project.domain.entity.*
import com.dc2026.exhibition.designer.domain.entity.Designer
import com.dc2026.exhibition.project.domain.model.ProjectType
import com.dc2026.exhibition.project.application.dto.*
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.util.UUID

interface ProjectRepository {
    fun findResponses(pageable: Pageable, designerId: UUID?, type: ProjectType?, keyword: String?, hashtagId: UUID?): Page<ProjectSummaryResult>
    fun findDetailResponse(id: UUID, designerId: UUID? = null): ProjectDetailResult?
    fun incrementViews(id: UUID, delta: Long = 1L): Long
    fun findDesignerForUpdate(projectId: UUID): Designer?
    fun findFileResponses(id: UUID): List<ProjectFileResult>?
    fun findHashtags(pageable: Pageable, keyword: String?): Page<HashtagResult>
    fun findActiveForUpdate(id: UUID): Project?
    fun existsTitle(title: String, excludingId: UUID?): Boolean
    fun findFiles(id: UUID): List<ProjectFile>
    fun findLinks(id: UUID): List<ProjectHashtag>
    fun getOrCreateHashtag(name: String, actorId: UUID): Hashtag
    fun deleteUnusedHashtags(): Int
    fun saveAndFlush(entity: Project): Project
    fun saveAndFlush(entity: ProjectFile): ProjectFile
    fun saveAndFlush(entity: ProjectHashtag): ProjectHashtag
    fun flush()
}
