package com.dc2026.exhibition.auth.infrastructure.jwt

import com.dc2026.exhibition.auth.domain.model.UserRole
import com.dc2026.exhibition.auth.application.port.AccessTokenGenerator
import com.dc2026.exhibition.common.model.AuthUser
import io.jsonwebtoken.Claims
import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.MalformedJwtException
import io.jsonwebtoken.UnsupportedJwtException
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.stereotype.Component
import java.security.SignatureException
import java.util.*

private val log: Logger = LoggerFactory.getLogger(JwtProvider::class.java)

@Component
class JwtProvider(
    private val properties: JwtProperties
) : AccessTokenGenerator {
    override fun generateAccessToken(userId: UUID, role: UserRole): String {
        return Jwts.builder()
            .subject(userId.toString())
            .claim("role", role.name)
            .issuedAt(Date())
            .expiration(Date(System.currentTimeMillis() + properties.accessExp))
            .signWith(properties.secretKey)
            .compact()
    }

    fun getAuthentication(token: String): Authentication {
        val claims = getClaims(token)
        val userId = UUID.fromString(claims.subject)
        val role = claims.get("role", String::class.java)

        return UsernamePasswordAuthenticationToken(
            AuthUser(userId, UserRole.valueOf(role)),
            null,
            listOf(SimpleGrantedAuthority("ROLE_$role"))
        )
    }

    fun validateToken(token: String): Boolean {
        try {
            Jwts.parser()
                .verifyWith(properties.secretKey)
                .build()
                .parseSignedClaims(token)
            return true
        } catch (e: SecurityException) {
            log.info("Invalid JWT signature.")
            log.trace("Invalid JWT signature trace: {}", e.message)
        } catch (e: MalformedJwtException) {
            log.info("Invalid JWT signature.")
            log.trace("Invalid JWT signature trace: {}", e.message)
        } catch (e: SignatureException) {
            log.info("Invalid JWT signature.")
            log.trace("Invalid JWT signature trace: {}", e.message)
        } catch (e: ExpiredJwtException) {
            log.info("Expired JWT token.")
            log.trace("Expired JWT token trace: {}", e.message)
        } catch (e: UnsupportedJwtException) {
            log.info("Unsupported JWT token.")
            log.trace("Unsupported JWT token trace: {}", e.message)
        } catch (e: IllegalArgumentException) {
            log.info("JWT token compact of handler are invalid.")
            log.trace("JWT token compact of handler are invalid trace: {}", e.message)
        }
        return false
    }

    fun getClaims(token: String): Claims {
        return Jwts.parser()
            .verifyWith(properties.secretKey)
            .build()
            .parseSignedClaims(token)
            .getPayload()
    }
}
