package com.dc2026.exhibition.designer.infrastructure.persistence.repository

import com.dc2026.exhibition.designer.application.repository.DesignerRepository
import com.dc2026.exhibition.designer.domain.entity.Designer
import com.dc2026.exhibition.designer.domain.entity.DesignerContact
import com.dc2026.exhibition.designer.domain.entity.DesignerIcon
import com.dc2026.exhibition.designer.domain.entity.QDesigner.designer
import com.dc2026.exhibition.designer.domain.entity.QDesignerContact.designerContact
import com.dc2026.exhibition.designer.domain.entity.QDesignerIcon.designerIcon
import com.dc2026.exhibition.designer.domain.model.DesignerMajorType
import com.dc2026.exhibition.designer.presentation.dto.DesignerContactResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerDetailResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerIconResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerOptionResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerSummaryResponse
import com.dc2026.exhibition.project.domain.entity.QProject.project
import com.dc2026.exhibition.project.presentation.dto.ProjectSummaryResponse
import com.querydsl.core.group.GroupBy
import com.querydsl.core.types.Projections
import com.querydsl.jpa.impl.JPAQueryFactory
import jakarta.persistence.LockModeType
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class DesignerRepositoryImpl(
    private val query: JPAQueryFactory,
    private val designers: DesignerJpaRepository,
    private val contacts: DesignerContactJpaRepository,
    private val icons: DesignerIconJpaRepository
) : DesignerRepository {
    private val contactProjection = Projections.constructor(
        DesignerContactResponse::class.java,
        designerContact.id,
        designerContact.designer.id,
        designerContact.type,
        designerContact.content,
        designerContact.createdAt,
        designerContact.url
    )
    private val iconProjection = Projections.constructor(
        DesignerIconResponse::class.java,
        designerIcon.id, designerIcon.designer.id, designerIcon.url, designerIcon.type, designerIcon.createdAt
    )
    private val designerProjection = Projections.constructor(
        DesignerResponse::class.java,
        designer.id, designer.name, designer.description, designer.majorType,
        GroupBy.set(contactProjection.skipNulls()), GroupBy.set(iconProjection.skipNulls()),
        designer.createdAt, designer.updatedAt, designer.englishName
    )
    private val projectSummaryProjection = Projections.constructor(
        ProjectSummaryResponse::class.java,
        project.id, project.title, project.designer.id, project.designer.name, project.designer.englishName,
        project.type, project.thumbnailUrl, project.boothImageUrl, project.createdAt
    ).skipNulls()

    override fun findOptions(): List<DesignerOptionResponse> = query.select(
        Projections.constructor(
            DesignerOptionResponse::class.java,
            designer.id, designer.name, designer.majorType
        )
    ).from(designer).where(designer.deletedAt.isNull)
        .orderBy(designer.name.asc(), designer.id.asc()).fetch()

    override fun findSummaries(
        pageable: Pageable,
        majorType: DesignerMajorType?,
        keyword: String?
    ): PageImpl<DesignerSummaryResponse> {
        val predicate = designer.deletedAt.isNull.and(majorType?.let(designer.majorType::eq))
            .and(keyword?.let { designer.name.containsIgnoreCase(it).or(designer.englishName.containsIgnoreCase(it)) })
        val nameOrder =
            if (pageable.sort.getOrderFor("name")?.isDescending == true) designer.name.desc() else designer.name.asc()
        // Apply pagination to designers before joining their one-to-many icons.
        val ids = query.select(designer.id).from(designer).where(predicate)
            .orderBy(nameOrder, designer.id.asc())
            .offset(pageable.offset).limit(pageable.pageSize.toLong()).fetch()
        val total = query.select(designer.count()).from(designer).where(predicate).fetchOne() ?: 0L
        if (ids.isEmpty()) return PageImpl(emptyList(), pageable, total)

        val content = query.from(designer)
            .leftJoin(designerIcon).on(designerIcon.designer.id.eq(designer.id), designerIcon.deletedAt.isNull)
            .where(designer.id.`in`(ids), designer.deletedAt.isNull)
            .orderBy(nameOrder, designer.id.asc(), designerIcon.createdAt.asc(), designerIcon.id.asc())
            .transform(
                GroupBy.groupBy(designer.id).list(
                    Projections.constructor(
                        DesignerSummaryResponse::class.java,
                        designer.id, designer.name, designer.englishName, designer.majorType,
                        GroupBy.list(iconProjection.skipNulls())
                    )
                )
            )
        return PageImpl(content, pageable, total)
    }

    override fun findResponses(pageable: Pageable, majorType: DesignerMajorType?): PageImpl<DesignerResponse> {
        val predicate = designer.deletedAt.isNull.and(majorType?.let(designer.majorType::eq))
        val ids = query.select(designer.id).from(designer).where(predicate)
            .orderBy(designer.createdAt.asc(), designer.id.asc())
            .offset(pageable.offset).limit(pageable.pageSize.toLong()).fetch()
        val total = query.select(designer.count()).from(designer).where(predicate).fetchOne() ?: 0L
        if (ids.isEmpty()) return PageImpl(emptyList(), pageable, total)
        val content = designerQuery().where(designer.id.`in`(ids), designer.deletedAt.isNull)
            .orderBy(
                designer.createdAt.asc(), designer.id.asc(), designerContact.createdAt.asc(), designerContact.id.asc(),
                designerIcon.createdAt.asc(), designerIcon.id.asc()
            )
            .transform(GroupBy.groupBy(designer.id).list(designerProjection))
        return PageImpl(content, pageable, total)
    }

    private fun designerQuery() = query.from(designer)
        .leftJoin(designerContact).on(designerContact.designer.id.eq(designer.id), designerContact.deletedAt.isNull)
        .leftJoin(designerIcon).on(designerIcon.designer.id.eq(designer.id), designerIcon.deletedAt.isNull)

    override fun findResponse(id: UUID): DesignerResponse? = designerQuery()
        .where(designer.id.eq(id), designer.deletedAt.isNull)
        .orderBy(
            designerContact.createdAt.asc(),
            designerContact.id.asc(),
            designerIcon.createdAt.asc(),
            designerIcon.id.asc()
        )
        .transform(GroupBy.groupBy(designer.id).`as`(designerProjection))[id]

    override fun findDetailResponse(id: UUID): DesignerDetailResponse? {
        val projection = Projections.constructor(
            DesignerDetailResponse::class.java,
            designer.id, designer.name, designer.description, designer.majorType,
            GroupBy.set(contactProjection.skipNulls()), GroupBy.set(iconProjection.skipNulls()),
            designer.createdAt, designer.updatedAt, designer.englishName, GroupBy.set(projectSummaryProjection)
        )
        return designerQuery()
            .leftJoin(project).on(project.designer.id.eq(designer.id), project.deletedAt.isNull)
            .where(designer.id.eq(id), designer.deletedAt.isNull)
            .orderBy(
                project.title.asc(), project.id.asc(), designerContact.createdAt.asc(), designerContact.id.asc(),
                designerIcon.createdAt.asc(), designerIcon.id.asc()
            )
            .transform(GroupBy.groupBy(designer.id).`as`(projection))[id]
    }

    override fun findContactResponses(designerId: UUID): List<DesignerContactResponse>? = query.from(designer)
        .leftJoin(designerContact).on(designerContact.designer.id.eq(designer.id), designerContact.deletedAt.isNull)
        .where(designer.id.eq(designerId), designer.deletedAt.isNull)
        .orderBy(designerContact.createdAt.asc(), designerContact.id.asc())
        .transform(GroupBy.groupBy(designer.id).`as`(GroupBy.list(contactProjection.skipNulls())))[designerId]

    override fun findIconResponses(designerId: UUID): List<DesignerIconResponse>? = query.from(designer)
        .leftJoin(designerIcon).on(designerIcon.designer.id.eq(designer.id), designerIcon.deletedAt.isNull)
        .where(designer.id.eq(designerId), designer.deletedAt.isNull)
        .orderBy(designerIcon.createdAt.asc(), designerIcon.id.asc())
        .transform(GroupBy.groupBy(designer.id).`as`(GroupBy.list(iconProjection.skipNulls())))[designerId]

    override fun findContactResponses(designerIds: Collection<UUID>): List<DesignerContactResponse> =
        if (designerIds.isEmpty()) emptyList() else query.select(contactProjection).from(designerContact)
            .where(designerContact.designer.id.`in`(designerIds), designerContact.deletedAt.isNull)
            .orderBy(designerContact.createdAt.asc(), designerContact.id.asc()).fetch()

    override fun findIconResponses(designerIds: Collection<UUID>): List<DesignerIconResponse> =
        if (designerIds.isEmpty()) emptyList() else query.select(iconProjection).from(designerIcon)
            .where(designerIcon.designer.id.`in`(designerIds), designerIcon.deletedAt.isNull)
            .orderBy(designerIcon.createdAt.asc(), designerIcon.id.asc()).fetch()

    override fun findActive(id: UUID): Designer? = query.selectFrom(designer)
        .where(designer.id.eq(id), designer.deletedAt.isNull).fetchOne()

    override fun existsActive(id: UUID): Boolean = query.selectOne().from(designer)
        .where(designer.id.eq(id), designer.deletedAt.isNull).fetchFirst() != null

    override fun findActiveForUpdate(id: UUID): Designer? = query.selectFrom(designer)
        .where(designer.id.eq(id), designer.deletedAt.isNull).setLockMode(LockModeType.PESSIMISTIC_WRITE).fetchOne()

    override fun exists(name: String, majorType: DesignerMajorType, excludingId: UUID?): Boolean =
        query.selectOne().from(designer)
            .where(
                designer.name.eq(name), designer.majorType.eq(majorType), designer.deletedAt.isNull,
                excludingId?.let(designer.id::ne)
            ).fetchFirst() != null

    override fun findContacts(designerIds: Collection<UUID>): List<DesignerContact> =
        if (designerIds.isEmpty()) emptyList() else query.selectFrom(designerContact)
            .where(designerContact.designer.id.`in`(designerIds), designerContact.deletedAt.isNull)
            .orderBy(designerContact.createdAt.asc(), designerContact.id.asc()).fetch()

    override fun findContact(designerId: UUID, contactId: UUID): DesignerContact? = query.selectFrom(designerContact)
        .where(
            designerContact.id.eq(contactId),
            designerContact.designer.id.eq(designerId),
            designerContact.deletedAt.isNull
        ).fetchOne()

    override fun findIcons(designerIds: Collection<UUID>): List<DesignerIcon> =
        if (designerIds.isEmpty()) emptyList() else query.selectFrom(designerIcon)
            .where(designerIcon.designer.id.`in`(designerIds), designerIcon.deletedAt.isNull)
            .orderBy(designerIcon.createdAt.asc(), designerIcon.id.asc()).fetch()

    override fun findIcon(designerId: UUID, iconId: UUID): DesignerIcon? = query.selectFrom(designerIcon)
        .where(designerIcon.id.eq(iconId), designerIcon.designer.id.eq(designerId), designerIcon.deletedAt.isNull)
        .fetchOne()

    override fun saveAndFlush(designer: Designer) = designers.saveAndFlush(designer)
    override fun saveAndFlush(contact: DesignerContact) = contacts.saveAndFlush(contact)
    override fun saveAndFlush(icon: DesignerIcon) = icons.saveAndFlush(icon)
    override fun flush() = designers.flush()
}
