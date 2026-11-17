package com.dc2026.exhibition.project.infrastructure.persistence.repository

import com.dc2026.exhibition.project.domain.entity.*
import org.springframework.data.repository.Repository
import java.util.UUID

interface ProjectJpaRepository : Repository<Project, UUID> {
    fun saveAndFlush(entity: Project): Project
    fun flush()
}
interface ProjectFileJpaRepository : Repository<ProjectFile, UUID> {
    fun saveAndFlush(entity: ProjectFile): ProjectFile
}
interface ProjectHashtagJpaRepository : Repository<ProjectHashtag, UUID> {
    fun saveAndFlush(entity: ProjectHashtag): ProjectHashtag
}
