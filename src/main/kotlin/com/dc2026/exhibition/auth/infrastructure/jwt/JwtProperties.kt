package com.dc2026.exhibition.auth.infrastructure.jwt

import io.jsonwebtoken.security.Keys
import org.springframework.boot.context.properties.ConfigurationProperties
import java.nio.charset.StandardCharsets
import javax.crypto.SecretKey


@ConfigurationProperties("jwt")
data class JwtProperties(
    private val secret: String,
    private val accessTokenExpiration: Long
) {
    val secretKey: SecretKey
        get() = Keys.hmacShaKeyFor(secret.toByteArray(StandardCharsets.UTF_8))

    val accessExp: Long
        get() = accessTokenExpiration
}