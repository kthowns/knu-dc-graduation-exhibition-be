package com.dc2026.exhibition.project.application.dto

import com.dc2026.exhibition.project.domain.model.ProjectFileType

data class ProjectFileInput(val fileType: ProjectFileType, val priority: Int, val url: String)
