package com.dc2026.exhibition.project.infrastructure.persistence

import com.dc2026.exhibition.designer.domain.entity.QDesignerContact.designerContact
import com.dc2026.exhibition.designer.domain.entity.Designer
import com.dc2026.exhibition.designer.domain.entity.QDesignerIcon.designerIcon
import com.dc2026.exhibition.designer.presentation.dto.DesignerContactResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerIconResponse
import com.dc2026.exhibition.designer.presentation.dto.DesignerResponse
import com.dc2026.exhibition.project.application.repository.ProjectRepository
import com.dc2026.exhibition.project.domain.entity.Hashtag
import com.dc2026.exhibition.project.domain.entity.Project
import com.dc2026.exhibition.project.domain.entity.ProjectFile
import com.dc2026.exhibition.project.domain.entity.ProjectHashtag
import com.dc2026.exhibition.project.domain.entity.QHashtag.hashtag
import com.dc2026.exhibition.project.domain.entity.QProject.project
import com.dc2026.exhibition.project.domain.entity.QProjectFile.projectFile
import com.dc2026.exhibition.project.domain.entity.QProjectHashtag.projectHashtag
import com.dc2026.exhibition.project.domain.model.ProjectType
import com.dc2026.exhibition.project.presentation.dto.HashtagResponse
import com.dc2026.exhibition.project.presentation.dto.ProjectDetailResponse
import com.dc2026.exhibition.project.presentation.dto.ProjectFileResponse
import com.dc2026.exhibition.project.presentation.dto.ProjectHashtagResponse
import com.dc2026.exhibition.project.presentation.dto.ProjectSummaryResponse
import com.github.f4b6a3.uuid.UuidCreator
import com.querydsl.core.group.GroupBy
import com.querydsl.core.types.Projections
import com.querydsl.jpa.JPAExpressions
import com.querydsl.jpa.impl.JPAQueryFactory
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID
import com.dc2026.exhibition.designer.domain.entity.QDesigner.designer as designerEntity

@Repository
class ProjectRepositoryImpl(
    private val query: JPAQueryFactory,
    private val em: EntityManager,
    private val projects: ProjectJpaRepository,
    private val files: ProjectFileJpaRepository,
    private val links: ProjectHashtagJpaRepository
) : ProjectRepository {
    private val summary = Projections.constructor(
        ProjectSummaryResponse::class.java, project.id, project.title,
        project.designer.id, project.designer.name, project.designer.englishName, project.type, project.thumbnailUrl,
        project.boothImageUrl, project.createdAt
    )
    private val fileProjection = Projections.constructor(
        ProjectFileResponse::class.java,
        projectFile.id, projectFile.fileType, projectFile.priority, projectFile.url, projectFile.createdAt
    )
    private val tagProjection = Projections.constructor(
        ProjectHashtagResponse::class.java,
        projectHashtag.id, projectHashtag.hashtag.id, projectHashtag.hashtag.name, projectHashtag.createdAt
    )
    private val visible = project.deletedAt.isNull.and(project.designer.deletedAt.isNull)

    override fun findResponses(
        pageable: Pageable,
        designerId: UUID?,
        type: ProjectType?,
        keyword: String?,
        hashtagId: UUID?
    ): PageImpl<ProjectSummaryResponse> {
        val predicate = visible.and(designerId?.let(project.designer.id::eq)).and(type?.let(project.type::eq))
            .and(keyword?.let {
                project.title.containsIgnoreCase(it)
                    .or(project.designer.name.containsIgnoreCase(it))
                    .or(project.designer.englishName.containsIgnoreCase(it))
                    .or(JPAExpressions.selectOne().from(projectHashtag)
                        .where(
                            projectHashtag.project.id.eq(project.id),
                            projectHashtag.deletedAt.isNull,
                            projectHashtag.hashtag.deletedAt.isNull,
                            projectHashtag.hashtag.name.containsIgnoreCase(it)
                        ).exists())
            })
            .and(hashtagId?.let { id ->
                JPAExpressions.selectOne().from(projectHashtag)
                    .where(
                        projectHashtag.project.id.eq(project.id), projectHashtag.hashtag.id.eq(id),
                        projectHashtag.deletedAt.isNull, projectHashtag.hashtag.deletedAt.isNull
                    ).exists()
            })
        val titleOrder =
            if (pageable.sort.getOrderFor("title")?.isDescending == true) project.title.desc() else project.title.asc()
        val viewsOrder =
            if (pageable.sort.getOrderFor("views")?.isDescending == true) project.views.desc() else project.views.asc()
        val primaryOrder = if (pageable.sort.getOrderFor("views") != null) viewsOrder else titleOrder
        val content = query.select(summary).from(project).where(predicate).orderBy(primaryOrder, project.id.asc())
            .offset(pageable.offset).limit(pageable.pageSize.toLong()).fetch()
        val count = query.select(project.count()).from(project).where(predicate).fetchOne() ?: 0L
        return PageImpl(content, pageable, count)
    }

    override fun incrementViews(id: UUID): Long = query.update(project)
        .set(project.views, project.views.add(1L))
        .where(
            project.id.eq(id), project.deletedAt.isNull,
            JPAExpressions.selectOne().from(designerEntity)
                .where(designerEntity.id.eq(project.designer.id), designerEntity.deletedAt.isNull).exists()
        )
        .execute()

    override fun findDetailResponse(id: UUID, designerId: UUID?): ProjectDetailResponse? {
        val contact = Projections.constructor(
            DesignerContactResponse::class.java,
            designerContact.id, designerContact.designer.id, designerContact.type, designerContact.content,
            designerContact.createdAt, designerContact.url
        ).skipNulls()
        val icon = Projections.constructor(
            DesignerIconResponse::class.java,
            designerIcon.id, designerIcon.designer.id, designerIcon.url, designerIcon.type, designerIcon.createdAt
        ).skipNulls()
        val designer = Projections.constructor(
            DesignerResponse::class.java,
            project.designer.id,
            project.designer.name,
            project.designer.description,
            project.designer.majorType,
            GroupBy.set(contact),
            GroupBy.set(icon),
            project.designer.createdAt,
            project.designer.updatedAt,
            project.designer.englishName
        )
        val projection = Projections.constructor(
            ProjectDetailResponse::class.java,
            project.id, project.title, designer, project.type, project.content, project.views,
            GroupBy.set(tagProjection.skipNulls()), GroupBy.set(fileProjection.skipNulls()),
            project.createdAt, project.thumbnailUrl, project.boothImageUrl, project.url
        )
        return query.from(project)
            .leftJoin(designerContact)
            .on(designerContact.designer.id.eq(project.designer.id), designerContact.deletedAt.isNull)
            .leftJoin(designerIcon).on(designerIcon.designer.id.eq(project.designer.id), designerIcon.deletedAt.isNull)
            .leftJoin(projectFile).on(projectFile.project.id.eq(project.id), projectFile.deletedAt.isNull)
            .leftJoin(projectHashtag).on(
                projectHashtag.project.id.eq(project.id), projectHashtag.deletedAt.isNull,
                projectHashtag.hashtag.deletedAt.isNull
            )
            .where(project.id.eq(id), visible, designerId?.let(project.designer.id::eq))
            .orderBy(
                projectHashtag.hashtag.name.asc(),
                projectHashtag.id.asc(),
                projectFile.priority.asc(),
                projectFile.id.asc(),
                designerContact.createdAt.asc(),
                designerContact.id.asc(),
                designerIcon.createdAt.asc(),
                designerIcon.id.asc()
            )
            .transform(GroupBy.groupBy(project.id).`as`(projection))[id]
    }

    override fun findDesignerForUpdate(projectId: UUID): Designer? =
        query.selectFrom(designerEntity)
            .where(
                designerEntity.deletedAt.isNull,
                JPAExpressions.selectOne().from(project)
                    .where(
                        project.id.eq(projectId), project.deletedAt.isNull,
                        project.designer.id.eq(designerEntity.id)
                    ).exists()
            )
            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
            .fetchOne()

    override fun findFileResponses(id: UUID): List<ProjectFileResponse>? = query.from(project)
        .leftJoin(projectFile).on(projectFile.project.id.eq(project.id), projectFile.deletedAt.isNull)
        .where(project.id.eq(id), visible)
        .orderBy(projectFile.priority.asc(), projectFile.id.asc())
        .transform(GroupBy.groupBy(project.id).`as`(GroupBy.list(fileProjection.skipNulls())))[id]

    override fun findHashtags(pageable: Pageable, keyword: String?): PageImpl<HashtagResponse> {
        val predicate =
            hashtag.deletedAt.isNull.and(keyword?.takeIf { it.isNotBlank() }?.let(hashtag.name::containsIgnoreCase))
        val content = query.select(
            Projections.constructor(
                HashtagResponse::class.java,
                hashtag.id,
                hashtag.name,
                hashtag.createdAt
            )
        )
            .from(hashtag).where(predicate).orderBy(hashtag.usageCount.desc(), hashtag.name.asc(), hashtag.id.asc())
            .offset(pageable.offset).limit(pageable.pageSize.toLong()).fetch()
        val count = query.select(hashtag.count()).from(hashtag).where(predicate).fetchOne() ?: 0L
        return PageImpl(content, pageable, count)
    }

    override fun findActiveForUpdate(id: UUID): Project? = query.selectFrom(project)
        .where(project.id.eq(id), project.deletedAt.isNull).setLockMode(LockModeType.PESSIMISTIC_WRITE).fetchOne()

    override fun existsTitle(title: String, excludingId: UUID?): Boolean = query.selectOne().from(project)
        .where(project.title.eq(title), project.deletedAt.isNull, excludingId?.let(project.id::ne)).fetchFirst() != null

    override fun findFiles(id: UUID): List<ProjectFile> = query.selectFrom(projectFile)
        .where(projectFile.project.id.eq(id), projectFile.deletedAt.isNull).fetch()

    override fun findLinks(id: UUID): List<ProjectHashtag> = query.selectFrom(projectHashtag)
        .where(projectHashtag.project.id.eq(id), projectHashtag.deletedAt.isNull).fetch()

    override fun getOrCreateHashtag(name: String, actorId: UUID): Hashtag {
        // 여러 프로젝트에서 같은 태그를 동시에 생성 가능
        em.createNativeQuery(
            """insert into hashtags (id,name,usage_count,created_at,updated_at,created_by,updated_by)
            values (:id,:name,0,:now,:now,:actor,:actor)
            on conflict (name) where deleted_at is null do nothing"""
        )
            .setParameter("id", UuidCreator.getTimeOrderedEpoch()).setParameter("name", name)
            .setParameter("now", Instant.now()).setParameter("actor", actorId).executeUpdate()
        return requireNotNull(
            query.selectFrom(hashtag).where(hashtag.name.eq(name), hashtag.deletedAt.isNull).fetchOne()
        )
    }

    @Transactional(propagation = Propagation.MANDATORY)
    override fun deleteUnusedHashtags(): Int {
        // 태그 연결 시 INSERT가 커밋까지 ROW EXCLUSIVE 테이블 잠금 유지
        // 태그 저장·정리 작업 간 순차 처리
        // READ COMMITTED 격리 수준에서 앞선 작업이 커밋한 연결 확인
        em.createNativeQuery("lock table hashtags in share row exclusive mode").executeUpdate()
        return em.createNativeQuery(
            """
            update hashtags h
            set usage_count = 0, deleted_at = current_timestamp, updated_at = current_timestamp,
                deleted_by = null, updated_by = null
            where h.deleted_at is null and not exists (
                select 1 from project_hashtags ph
                join projects p on p.id = ph.project_id
                join designers d on d.id = p.designer_id
                where ph.hashtag_id = h.id and ph.deleted_at is null
                    and p.deleted_at is null and d.deleted_at is null
            )
        """.trimIndent()
        ).executeUpdate()
    }

    override fun saveAndFlush(entity: Project) = projects.saveAndFlush(entity)
    override fun saveAndFlush(entity: ProjectFile) = files.saveAndFlush(entity)
    override fun saveAndFlush(entity: ProjectHashtag) = links.saveAndFlush(entity)
    override fun flush() = projects.flush()
}
