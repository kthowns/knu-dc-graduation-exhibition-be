package com.dc2026.exhibition.common.dto

import org.springframework.data.domain.Page
import org.springframework.data.domain.Slice

data class PageResponse<T>(
    val content: List<T> = listOf(),
    val totalPages: Int?,
    val size: Int,
    val totalElements: Long?,
    val page: Int,
    val hasNext: Boolean
) {
    companion object {
        fun <T : Any> of(page: Page<T>): PageResponse<T> {
            return PageResponse(
                page.content,
                page.totalPages,
                page.size,
                page.totalElements,
                page.number,
                page.hasNext()
            )
        }

        fun <T : Any> of(slice: Slice<T>): PageResponse<T> {
            return PageResponse(
                slice.content,
                null,
                slice.size,
                null,
                slice.number,
                slice.hasNext()
            )
        }
    }
}
