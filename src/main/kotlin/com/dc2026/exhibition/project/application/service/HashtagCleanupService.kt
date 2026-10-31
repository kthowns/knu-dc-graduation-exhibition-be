package com.dc2026.exhibition.project.application.service

import com.dc2026.exhibition.project.application.repository.ProjectRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class HashtagCleanupService(private val repository: ProjectRepository) {
    @Transactional
    fun cleanup(): Int = repository.deleteUnusedHashtags()
}
