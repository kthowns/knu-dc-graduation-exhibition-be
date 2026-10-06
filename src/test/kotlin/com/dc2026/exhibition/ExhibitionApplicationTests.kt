package com.dc2026.exhibition

import com.dc2026.exhibition.support.PostgreSqlTestConfiguration
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles

@SpringBootTest
@ActiveProfiles("integration")
@Import(PostgreSqlTestConfiguration::class)
class ExhibitionApplicationTests {

    @Test
    fun contextLoads() {
    }

}
