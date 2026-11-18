package com.dc2026.exhibition.common.model

const val IMAGE_FILE_KEY_PATTERN = "[A-Za-z0-9_-][A-Za-z0-9._-]*"

private val imageFileKeyRegex = Regex(IMAGE_FILE_KEY_PATTERN)

fun isImageFileKey(value: String): Boolean = imageFileKeyRegex.matches(value)
