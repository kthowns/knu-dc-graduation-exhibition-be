package com.dc2026.exhibition.backoffice.infrastructure.security

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.annotation.Order
import org.springframework.security.authentication.ProviderManager
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.invoke
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain

@Configuration
class BackofficeSecurityConfig {
    @Bean
    @Order(1)
    fun backofficeSecurityFilterChain(
        http: HttpSecurity, adminAuthenticationProvider: AdminAuthenticationProvider
    ): SecurityFilterChain {
        http {
            securityMatcher("/admin", "/admin/**")
            authenticationManager = ProviderManager(adminAuthenticationProvider)
            sessionManagement { sessionCreationPolicy = SessionCreationPolicy.IF_REQUIRED }
            authorizeHttpRequests {
                authorize("/admin/login", permitAll)
                authorize("/admin/assets/**", permitAll)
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
        // CSRF protection and session fixation protection use Spring Security defaults.
        return http.build()
    }
}
