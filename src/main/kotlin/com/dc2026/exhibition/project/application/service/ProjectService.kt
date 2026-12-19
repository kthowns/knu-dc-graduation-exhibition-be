package com.dc2026.exhibition.project.application.service

import com.dc2026.exhibition.common.model.isImageFileKey
import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode
import com.dc2026.exhibition.common.event.ViewRecordedEvent
import com.dc2026.exhibition.common.port.ViewTarget
import org.springframework.context.ApplicationEventPublisher
import com.dc2026.exhibition.designer.application.repository.DesignerRepository
import com.dc2026.exhibition.project.application.repository.ProjectRepository
import com.dc2026.exhibition.project.application.repository.HashtagUsageRepository
import com.dc2026.exhibition.project.domain.entity.Project
import com.dc2026.exhibition.project.domain.entity.ProjectFile
import com.dc2026.exhibition.project.domain.entity.ProjectHashtag
import com.dc2026.exhibition.project.domain.exception.ProjectErrorCode
import com.dc2026.exhibition.project.domain.model.ProjectFileType
import com.dc2026.exhibition.project.domain.model.ProjectType
import com.dc2026.exhibition.project.domain.model.YouTubeVideo
import com.dc2026.exhibition.project.application.dto.*
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.net.URI
import java.util.UUID
import com.dc2026.exhibition.auth.application.service.BackofficeAccess

@Service
@Transactional(readOnly = true)
class ProjectService(private val repository: ProjectRepository, private val designers: DesignerRepository,
                     private val access: BackofficeAccess, private val usage: HashtagUsageRepository,
                     private val eventPublisher: ApplicationEventPublisher) {
    fun getProjects(page: Int, size: Int, designerId: UUID?, type: ProjectType?, sort: String = "title,asc",
                    keyword: String? = null, hashtagId: UUID? = null): PageResponse<ProjectSummaryResult> {
        if (keyword != null && keyword.length > 255) badRequest()
        val normalizedKeyword = keyword?.trim()?.takeIf { it.isNotEmpty() }
        val direction = when (sort) {
            "title,asc" -> Sort.Direction.ASC
            "title,desc" -> Sort.Direction.DESC
            "views,asc" -> Sort.Direction.ASC
            "views,desc" -> Sort.Direction.DESC
            else -> badRequest()
        }
        val property = if (sort.startsWith("views,")) "views" else "title"
        return PageResponse.of(repository.findResponses(pageable(page, size, Sort.by(direction, property)), designerId, type, normalizedKeyword, hashtagId))
    }
    fun getPublicProject(id: UUID): ProjectDetailResult {
        val detail = repository.findDetailResponse(id) ?: notFound()
        eventPublisher.publishEvent(ViewRecordedEvent(ViewTarget.PROJECT, id))
        return detail
    }

    fun getProject(id: UUID): ProjectDetailResult = repository.findDetailResponse(id) ?: notFound()
    fun getBackofficeProject(id: UUID): ProjectDetailResult =
        repository.findDetailResponse(id, access.queryDesignerId()) ?: notFound()
    fun getFiles(id: UUID): List<ProjectFileResult> {
        return repository.findFileResponses(id) ?: notFound()
    }
    fun getHashtags(page: Int, size: Int, keyword: String?): PageResponse<HashtagResult> {
        if (keyword != null && keyword.length > 255) badRequest()
        return PageResponse.of(repository.findHashtags(pageable(page, size), keyword))
    }
    fun getDesignerOptions() = designers.findOptions(access.queryDesignerId())

    @Transactional @PreAuthorize("hasAnyRole('ADMIN','DESIGNER')")
    fun create(
        designerId: UUID, title: String, type: ProjectType, files: List<ProjectFileInput>, content: String,
        hashtags: List<String>, thumbnailUrl: String?, boothImageUrl: String?, url: String?, actorId: UUID
    ): ProjectDetailResult {
        validate(title, content)
        val normalizedFiles = normalizeFiles(files)
        val thumbnail = normalizeThumbnail(thumbnailUrl, normalizedFiles)
        val boothImage = normalizeStandaloneImageUrl(boothImageUrl)
        val normalizedUrl = normalizeUrl(url)
        val tags = normalizeTags(hashtags)
        val designer = designers.findActiveForUpdate(designerId) ?: notFound()
        access.requireDesigner(requireNotNull(designer.id))
        checkTitle(title)
        val project = persist { repository.saveAndFlush(Project(designer, title, type, content).apply {
            this.thumbnailUrl = thumbnail
            this.boothImageUrl = boothImage
            this.url = normalizedUrl
        }) }
        synchronizeFiles(project, normalizedFiles, actorId)
        synchronizeTags(project, tags, actorId)
        repository.flush()
        return getProject(requireNotNull(project.id))
    }

    @Transactional @PreAuthorize("hasAnyRole('ADMIN','DESIGNER')")
    fun update(
        id: UUID, title: String, type: ProjectType, files: List<ProjectFileInput>, content: String,
        hashtags: List<String>, thumbnailUrl: String?, boothImageUrl: String?, url: String?, actorId: UUID
    ): ProjectDetailResult {
        validate(title, content)
        val normalizedFiles = normalizeFiles(files)
        val thumbnail = normalizeThumbnail(thumbnailUrl, normalizedFiles)
        val boothImage = normalizeStandaloneImageUrl(boothImageUrl)
        val normalizedUrl = normalizeUrl(url)
        val tags = normalizeTags(hashtags)
        val project = activeProjectForUpdate(id)
        checkTitle(title, id)
        project.title = title
        project.type = type
        project.content = content
        project.thumbnailUrl = thumbnail
        project.boothImageUrl = boothImage
        project.url = normalizedUrl
        persist { repository.flush() }
        synchronizeFiles(project, normalizedFiles, actorId)
        synchronizeTags(project, tags, actorId)
        repository.flush()
        return getProject(id)
    }

    @Transactional @PreAuthorize("hasAnyRole('ADMIN','DESIGNER')")
    fun delete(id: UUID, actorId: UUID) {
        val project = activeProjectForUpdate(id)
        val links = repository.findLinks(id)
        repository.findFiles(id).forEach { it.delete(actorId) }
        links.forEach { it.delete(actorId) }
        project.delete(actorId)
        val ids = links.map { requireNotNull(it.hashtag.id) }.toSet()
        val stillUsed = usage.findUsedTagIds(requireNotNull(project.designer.id), ids)
        usage.adjustCounts((ids - stillUsed).associateWith { -1L })
    }

    // 디자이너 연쇄 삭제와 동일하게 디자이너 → 프로젝트 순서로 잠금
    private fun activeProjectForUpdate(id: UUID): Project {
        val designer = repository.findDesignerForUpdate(id) ?: notFound()
        access.requireDesigner(requireNotNull(designer.id))
        return repository.findActiveForUpdate(id) ?: notFound()
    }

    private fun synchronizeFiles(project: Project, requested: List<ProjectFileInput>, actorId: UUID) {
        val id = requireNotNull(project.id)
        val existing = repository.findFiles(id)
        fun matches(file: ProjectFile, input: ProjectFileInput) =
            file.fileType == input.fileType && file.priority == input.priority && file.url == input.url
        existing.filter { old -> requested.none { matches(old, it) } }.forEach { it.delete(actorId) }
        repository.flush()
        requested.filter { input -> existing.none { matches(it, input) } }.forEach {
            persist { repository.saveAndFlush(ProjectFile(project, it.fileType, it.priority, it.url)) }
        }
    }

    private fun synchronizeTags(project: Project, names: List<String>, actorId: UUID) {
        val existing = repository.findLinks(requireNotNull(project.id))
        val tags = names.sorted().map { repository.getOrCreateHashtag(it, actorId) }
        val ids = tags.map { requireNotNull(it.id) }.toSet()
        val removed = existing.filter { it.hashtag.id !in ids }
        val added = tags.filter { tag -> existing.none { it.hashtag.id == tag.id } }
        val addedIds = added.map { requireNotNull(it.id) }.toSet()
        val removedIds = removed.map { requireNotNull(it.hashtag.id) }.toSet()
        val designerId = requireNotNull(project.designer.id)
        val alreadyUsed = usage.findUsedTagIds(designerId, addedIds)
        removed.forEach { it.delete(actorId) }
        repository.flush()
        added.forEach {
            repository.saveAndFlush(ProjectHashtag(project, it))
        }
        val stillUsed = usage.findUsedTagIds(designerId, removedIds)
        usage.adjustCounts(buildMap {
            (removedIds - stillUsed).forEach { put(it, -1L) }
            (addedIds - alreadyUsed).forEach { put(it, 1L) }
        })
    }

    private fun validate(title: String, content: String) {
        if (title.isBlank() || title.length > 255 || content.isBlank() || content.length > 500) badRequest()
    }
    private fun normalizeTags(tags: List<String>): List<String> {
        if (tags.size > 3) badRequest()
        return tags.map {
            it.trim().removePrefix("#").also { name -> if (name.isBlank() || name.length > 10) badRequest() }
        }.distinct()
    }
    private fun normalizeFiles(files: List<ProjectFileInput>): List<ProjectFileInput> {
        if (files.count { it.fileType == ProjectFileType.IMAGE } > 10 ||
            files.count { it.fileType == ProjectFileType.VIDEO } > 1) badRequest()
        val normalized = files.map {
            if (it.priority < 0 || it.url.isBlank() || it.url.length > 255) badRequest()
            val url = if (it.fileType == ProjectFileType.VIDEO) YouTubeVideo.parse(it.url).url else {
                val value = it.url.trim()
                val uri = try { URI(value) } catch (_: Exception) { badRequest() }
                if (!isImageFileKey(value) &&
                    !(uri.scheme in setOf("https", "http") && uri.host != null && uri.userInfo == null)) badRequest()
                value
            }
            it.copy(url = url)
        }
        if (normalized.map { it.priority }.distinct().size != normalized.size ||
            normalized.map { it.url }.distinct().size != normalized.size) throw BusinessException(ProjectErrorCode.DUPLICATE_FILE)
        return normalized.sortedBy { it.priority }
    }
    private fun normalizeThumbnail(value: String?, files: List<ProjectFileInput>): String? {
        val url = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (files.none { it.fileType == ProjectFileType.IMAGE && it.url == url }) badRequest()
        return url
    }

    private fun normalizeUrl(value: String?): String? {
        val url = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (url.length > 255) badRequest()
        val uri = try { URI(url) } catch (_: Exception) { badRequest() }
        if (uri.scheme?.lowercase() !in setOf("https", "http") || uri.host == null || uri.userInfo != null) badRequest()
        return url
    }

    private fun normalizeStandaloneImageUrl(value: String?): String? {
        val url = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (url.length > 255) badRequest()
        val uri = try { URI(url) } catch (_: Exception) { badRequest() }
        if (!isImageFileKey(url) &&
            !(uri.scheme in setOf("https", "http") && uri.host != null && uri.userInfo == null)) badRequest()
        return url
    }

    private fun checkTitle(title: String, excludingId: UUID? = null) {
        if (repository.existsTitle(title, excludingId)) throw BusinessException(ProjectErrorCode.DUPLICATE_TITLE)
    }
    private fun <T> persist(action: () -> T): T = try { action() } catch (exception: DataIntegrityViolationException) {
        val messages = generateSequence<Throwable>(exception) { it.cause }.mapNotNull { it.message }.toList()
        val error = when {
            messages.any { "uk_projects_title" in it } -> ProjectErrorCode.DUPLICATE_TITLE
            messages.any { "uk_project_files_project_id_" in it } -> ProjectErrorCode.DUPLICATE_FILE
            else -> throw exception
        }
        throw BusinessException(error)
    }
    private fun pageable(page: Int, size: Int, sort: Sort = Sort.by(Sort.Direction.DESC, "createdAt", "id")): PageRequest {
        if (page < 0 || size !in 1..100) badRequest()
        return PageRequest.of(page, size, sort)
    }
    private fun badRequest(): Nothing = throw BusinessException(CommonErrorCode.BAD_REQUEST)
    private fun notFound(): Nothing = throw BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND)
}
