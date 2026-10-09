package com.dc2026.exhibition.professor.infrastructure.persistence.repository

import com.dc2026.exhibition.professor.domain.entity.Professor
import com.dc2026.exhibition.professor.domain.entity.ProfessorContact
import org.springframework.data.repository.Repository
import java.util.UUID

interface ProfessorJpaRepository : Repository<Professor, UUID> {
    fun saveAndFlush(entity: Professor): Professor
    fun flush()
}

interface ProfessorContactJpaRepository : Repository<ProfessorContact, UUID> {
    fun saveAndFlush(entity: ProfessorContact): ProfessorContact
}
