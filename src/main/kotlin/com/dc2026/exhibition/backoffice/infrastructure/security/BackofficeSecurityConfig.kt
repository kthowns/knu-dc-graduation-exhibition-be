package com.dc2026.exhibition.backoffice.infrastructure.security

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.annotation.Order
import org.springframework.security.authentication.ProviderManager
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.invoke
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.access.intercept.AuthorizationFilter
import com.dc2026.exhibition.auth.application.repository.AdminUserRepository

@Configuration
class BackofficeSecurityConfig {
    @Bean
    @Order(1)
    fun backofficeSecurityFilterChain(
        http: HttpSecurity, adminAuthenticationProvider: AdminAuthenticationProvider, users: AdminUserRepository
    ): SecurityFilterChain {
        http {
            securityMatcher("/admin", "/admin/**", *documentationPaths)
            authenticationManager = ProviderManager(adminAuthenticationProvider)
            sessionManagement { sessionCreationPolicy = SessionCreationPolicy.IF_REQUIRED }
            authorizeHttpRequests {
                authorize("/admin/login", permitAll)
                authorize("/admin/assets/**", permitAll)
                documentationPaths.forEach { authorize(it, hasRole("ADMIN")) }
                authorize("/admin", hasAnyRole("ADMIN", "DESIGNER"))
                authorize("/admin/", hasAnyRole("ADMIN", "DESIGNER"))
                authorize("/admin/designers/new", hasRole("ADMIN"))
                authorize("/admin/designers/*/delete", hasRole("ADMIN"))
                authorize("/admin/designers/*/icons", hasRole("ADMIN"))
                authorize("/admin/designers/*/icons/**", hasRole("ADMIN"))
                authorize("/admin/designers", hasAnyRole("ADMIN", "DESIGNER"))
                authorize("/admin/designers/**", hasAnyRole("ADMIN", "DESIGNER"))
                authorize("/admin/projects", hasAnyRole("ADMIN", "DESIGNER"))
                authorize("/admin/projects/**", hasAnyRole("ADMIN", "DESIGNER"))
                authorize("/admin/uploads/images", hasAnyRole("ADMIN", "DESIGNER"))
                authorize(org.springframework.http.HttpMethod.POST, "/admin/reports", hasAnyRole("ADMIN", "DESIGNER"))
                authorize(anyRequest, hasRole("ADMIN"))
            }
            formLogin {
                loginPage = "/admin/login"
                loginProcessingUrl = "/admin/login"
                defaultSuccessUrl("/admin", true)
                failureUrl = "/admin/login?error"
            }
            logout {
                logoutUrl = "/admin/logout"
                logoutSuccessUrl = "/admin/login?logout"
                invalidateHttpSession = true
                deleteCookies("JSESSIONID")
            }
        }
        http.addFilterBefore(AccountExpirationFilter(users), AuthorizationFilter::class.java)
        // CSRF 방어와 세션 고정 공격 방어는 Spring Security 기본 설정을 사용
        return http.build()
    }

    private val documentationPaths = arrayOf(
        "/api/my-docs", "/api/swagger-ui/**",
        "/api/api-spec", "/api/api-spec/**", "/api/api-spec.yaml"
    )
}
