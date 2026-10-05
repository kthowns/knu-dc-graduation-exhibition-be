package com.dc2026.exhibition.auth.application.repository

import com.dc2026.exhibition.auth.domain.entity.User

interface AdminUserRepository {
    fun findByUsername(username: String): User?
}