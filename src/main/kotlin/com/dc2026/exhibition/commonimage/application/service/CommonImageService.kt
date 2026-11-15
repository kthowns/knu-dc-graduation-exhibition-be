package com.dc2026.exhibition.commonimage.application.service

import com.dc2026.exhibition.common.dto.PageResponse
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode
import com.dc2026.exhibition.commonimage.domain.entity.CommonImage
import com.dc2026.exhibition.commonimage.domain.model.CommonImageType
import com.dc2026.exhibition.commonimage.application.repository.CommonImageRepository
import com.dc2026.exhibition.commonimage.domain.exception.CommonImageErrorCode
import com.github.f4b6a3.uuid.UuidCreator
import org.springframework.data.domain.AuditorAware
import org.springframework.data.domain.PageRequest
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.annotation.Isolation
import java.net.URI
import java.util.UUID

@Service
@Transactional(readOnly = true)
class CommonImageService(private val repository: CommonImageRepository, private val auditor: AuditorAware<UUID>) {
    fun list(type: CommonImageType, page: Int, size: Int) = run {
        if (page < 0 || size !in 1..100) badRequest()
        PageResponse.of(repository.findResponses(type, PageRequest.of(page, size)))
    }
    fun get(id: UUID) = repository.findResponse(id) ?: notFound()

    @Transactional(isolation = Isolation.READ_COMMITTED) @PreAuthorize("hasRole('ADMIN')")
    fun create(name: String, url: String, type: CommonImageType): UUID {
        validate(name, url)
        repository.lockTypes(listOf(type))
        val id = UuidCreator.getTimeOrderedEpoch()
        val createdBy = auditor.currentAuditor.orElseThrow { BusinessException(CommonErrorCode.UNAUTHORIZED) }
        repository.insert(id, name.trim(), url.trim(), type, createdBy)
        return id
    }

    @Transactional(isolation = Isolation.READ_COMMITTED) @PreAuthorize("hasRole('ADMIN')")
    fun update(id: UUID, name: String, url: String, type: CommonImageType) {
        validate(name, url)
        val image = lockedImage(id, type)
        if (image.type != type) {
            image.priority = repository.nextPriority(type)
            image.type = type
        }
        image.name = name.trim()
        image.url = url.trim()
        repository.flush()
    }

    @Transactional(isolation = Isolation.READ_COMMITTED) @PreAuthorize("hasRole('ADMIN')")
    fun delete(id: UUID, actorId: UUID) {
        lockedImage(id).delete(actorId)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED) @PreAuthorize("hasRole('ADMIN')")
    fun move(id: UUID, direction: String): Pair<CommonImageType, Int> {
        if (direction !in setOf("up", "down")) badRequest()
        val image = lockedImage(id)
        val neighbor = repository.neighbor(image, direction == "up")
        if (neighbor != null) {
            val original = image.priority
            val target = neighbor.priority
            image.priority = -original
            repository.flush()
            neighbor.priority = original
            repository.flush()
            image.priority = target
            repository.flush()
        }
        return image.type to (repository.countBefore(image) / 20).toInt()
    }

    private fun lockedImage(id: UUID, destination: CommonImageType? = null): CommonImage {
        // 잠금 전에는 DTO로 타입만 확인하여 엔티티를 영속성 컨텍스트에 적재하지 않는다.
        val source = get(id).type
        repository.lockTypes(listOfNotNull(source, destination))
        val image = repository.findActive(id) ?: notFound()
        if (image.type != source) throw BusinessException(CommonImageErrorCode.CONCURRENT_CHANGE)
        return image
    }
    private fun validate(name: String, value: String) {
        if (name.isBlank() || name.length > 255 || value.isBlank()) badRequest()
        val url = value.trim()
        val uri = try { URI(url) } catch (_: Exception) { badRequest() }
        if (!(url.startsWith("/api/images/") && !url.contains("..") && uri.scheme == null && uri.rawAuthority == null) &&
            !(uri.scheme in setOf("http", "https") && uri.host != null && uri.userInfo == null)) badRequest()
    }
    private fun badRequest(): Nothing = throw BusinessException(CommonErrorCode.BAD_REQUEST)
    private fun notFound(): Nothing = throw BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND)
}
