package com.dc2026.exhibition.common.config

import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Info
import io.swagger.v3.oas.models.security.SecurityScheme
import io.swagger.v3.oas.models.security.SecurityRequirement
import io.swagger.v3.oas.models.servers.Server
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class OpenApiConfig {
    @Bean
    fun exhibitionOpenApi(): OpenAPI = OpenAPI()
        .info(Info().title("DC Exhibition API").version("v1")
            .description("공개 API 명세입니다. 문서 조회는 백오피스 로그인 세션을 사용하며, API 호출 인증은 기존 JWT 방식을 사용합니다."))
        .servers(listOf(Server().url("/")))
        // Public operations remain callable without a token; Authorize can supply JWT optionally.
        .addSecurityItem(SecurityRequirement())
        .addSecurityItem(SecurityRequirement().addList("bearerAuth"))
        .components(Components().addSecuritySchemes("bearerAuth", SecurityScheme()
            .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
}
