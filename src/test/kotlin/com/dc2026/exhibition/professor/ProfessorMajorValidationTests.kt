package com.dc2026.exhibition.professor

import com.dc2026.exhibition.backoffice.presentation.dto.ProfessorForm
import com.dc2026.exhibition.professor.presentation.dto.CreateProfessorRequest
import com.dc2026.exhibition.professor.presentation.dto.UpdateProfessorRequest
import jakarta.validation.Validation
import org.junit.jupiter.api.Test
import kotlin.test.*

class ProfessorMajorValidationTests {
    @Test fun `create update and admin form enforce required primary and 64 character limits`() {
        Validation.buildDefaultValidatorFactory().use { factory ->
            val validator = factory.validator
            fun requests(primary: String?, secondary: String?) = listOf(
                CreateProfessorRequest("교수", "캠퍼스", "연구실", primaryMajor = primary, secondaryMajor = secondary),
                UpdateProfessorRequest("교수", "캠퍼스", "연구실", primaryMajor = primary, secondaryMajor = secondary),
                ProfessorForm("교수", "캠퍼스", "연구실", primaryMajor = primary, secondaryMajor = secondary)
            )
            for (secondary in listOf(null, "", "가".repeat(64))) {
                requests("가".repeat(64), secondary).forEach { assertTrue(validator.validate(it).isEmpty()) }
            }
            for (primary in listOf(null, "", " ", "가".repeat(65))) {
                requests(primary, null).forEach { request ->
                    assertTrue(validator.validate(request).any { it.propertyPath.toString() == "primaryMajor" })
                }
            }
            requests("주전공", "가".repeat(65)).forEach { request ->
                assertTrue(validator.validate(request).any { it.propertyPath.toString() == "secondaryMajor" })
            }
        }
    }
}
