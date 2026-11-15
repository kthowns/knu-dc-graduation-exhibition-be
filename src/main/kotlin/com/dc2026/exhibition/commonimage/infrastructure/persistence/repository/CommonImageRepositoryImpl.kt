package com.dc2026.exhibition.commonimage.infrastructure.persistence.repository

import com.dc2026.exhibition.commonimage.application.repository.CommonImageRepository
import com.dc2026.exhibition.commonimage.domain.entity.CommonImage
import com.dc2026.exhibition.commonimage.domain.model.CommonImageType
import com.dc2026.exhibition.commonimage.domain.entity.QCommonImage.commonImage
import com.dc2026.exhibition.commonimage.presentation.dto.CommonImageResponse
import com.querydsl.core.types.Projections
import com.querydsl.jpa.impl.JPAQueryFactory
import jakarta.persistence.EntityManager
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Repository
import java.util.UUID
import com.dc2026.exhibition.common.exception.BusinessException
import com.dc2026.exhibition.common.exception.CommonErrorCode

@Repository
class CommonImageRepositoryImpl(
    private val query: JPAQueryFactory,
    private val em: EntityManager,
    private val images: CommonImageJpaRepository
) : CommonImageRepository {
    private val projection = Projections.constructor(CommonImageResponse::class.java,
        commonImage.id, commonImage.name, commonImage.url, commonImage.type, commonImage.priority, commonImage.createdAt)

    override fun findResponses(type: CommonImageType, pageable: Pageable): PageImpl<CommonImageResponse> {
        val predicate = commonImage.deletedAt.isNull.and(commonImage.type.eq(type))
        val content = query.select(projection).from(commonImage).where(predicate)
            .orderBy(commonImage.priority.asc()).offset(pageable.offset).limit(pageable.pageSize.toLong()).fetch()
        val total = query.select(commonImage.count()).from(commonImage).where(predicate).fetchOne() ?: 0L
        return PageImpl(content, pageable, total)
    }

    override fun findResponse(id: UUID): CommonImageResponse? = query.select(projection).from(commonImage)
        .where(commonImage.id.eq(id), commonImage.deletedAt.isNull).fetchOne()

    override fun findActive(id: UUID): CommonImage? = query.selectFrom(commonImage)
        .where(commonImage.id.eq(id), commonImage.deletedAt.isNull)
        .fetchOne()

    override fun lockTypes(types: Collection<CommonImageType>) {
        em.createNativeQuery("SELECT set_config('lock_timeout', '1s', true)").singleResult
        // 100: 공용 이미지 namespace. 타입 키는 enum의 선언 순서와 무관하게 고정한다.
        types.map(::typeKey).distinct().sorted().forEach { key ->
            em.createNativeQuery("SELECT 1 FROM pg_advisory_xact_lock(100, :typeKey)")
                .setParameter("typeKey", key).resultList
        }
    }

    private fun typeKey(type: CommonImageType): Int = when (type) {
        CommonImageType.MAKING_PROCESS -> 1
        CommonImageType.EXHIBITION_VIEW -> 2
    }

    override fun nextPriority(type: CommonImageType): Int {
        val max = query.select(commonImage.priority.max()).from(commonImage)
            .where(commonImage.type.eq(type), commonImage.deletedAt.isNull).fetchOne() ?: 0
        if (max == Int.MAX_VALUE) throw BusinessException(CommonErrorCode.BAD_REQUEST)
        return max + 1
    }

    override fun neighbor(image: CommonImage, up: Boolean): CommonImage? = query.selectFrom(commonImage)
        .where(commonImage.type.eq(image.type), commonImage.deletedAt.isNull,
            if (up) commonImage.priority.lt(image.priority) else commonImage.priority.gt(image.priority))
        .orderBy(if (up) commonImage.priority.desc() else commonImage.priority.asc())
        .limit(1).fetchOne()

    override fun countBefore(image: CommonImage): Long = query.select(commonImage.count()).from(commonImage)
        .where(commonImage.type.eq(image.type), commonImage.deletedAt.isNull, commonImage.priority.lt(image.priority)).fetchOne() ?: 0L

    override fun insert(id: UUID, name: String, url: String, type: CommonImageType, createdBy: UUID) {
        check(images.insert(id, name, url, type.name, createdBy) == 1)
    }
    override fun flush() = images.flush()
}
