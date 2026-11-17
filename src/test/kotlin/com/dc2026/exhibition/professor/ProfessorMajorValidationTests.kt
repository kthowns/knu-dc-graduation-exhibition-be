package com.dc2026.exhibition.professor

import com.dc2026.exhibition.backoffice.presentation.dto.ProfessorForm
import jakarta.validation.Validation
import org.junit.jupiter.api.Test
import kotlin.test.*

class ProfessorMajorValidationTests {
    @Test fun `create update and admin form enforce required primary and 64 character limits`() {
        Validation.buildDefaultValidatorFactory().use { factory ->
            val validator = factory.validator
            for (secondary in listOf(null, "", "가".repeat(64))) {
                assertTrue(validator.validate(ProfessorForm("교수", "캠퍼스", "연구실", primaryMajor = "가".repeat(64), secondaryMajor = secondary)).isEmpty())
            }
            for (primary in listOf(null, "", " ", "가".repeat(65))) {
                val form = ProfessorForm("교수", "캠퍼스", "연구실", primaryMajor = primary)
                assertTrue(validator.validate(form).any { it.propertyPath.toString() == "primaryMajor" })
            }
            val form = ProfessorForm("교수", "캠퍼스", "연구실", primaryMajor = "주전공", secondaryMajor = "가".repeat(65))
            assertTrue(validator.validate(form).any { it.propertyPath.toString() == "secondaryMajor" })
        }
    }
}
