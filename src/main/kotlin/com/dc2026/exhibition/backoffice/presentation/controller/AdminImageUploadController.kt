package com.dc2026.exhibition.backoffice.presentation.controller

import com.dc2026.exhibition.backoffice.application.service.ImageUploadFailedException
import com.dc2026.exhibition.backoffice.application.service.ImageUploadService
import com.dc2026.exhibition.backoffice.presentation.dto.StoredImage
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MaxUploadSizeExceededException
import org.springframework.web.multipart.MultipartFile
import javax.imageio.IIOException

@RestController
class AdminImageUploadController(
    private val uploads: ImageUploadService
) {
    @PostMapping("/admin/uploads/images", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @ResponseStatus(HttpStatus.CREATED)
    fun upload(@RequestParam file: MultipartFile): StoredImage = StoredImage(url = uploads.upload(file.bytes))

    @ExceptionHandler(IllegalArgumentException::class, IIOException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun invalidImage(exception: Exception) = mapOf("message" to (exception.message ?: "올바른 이미지를 업로드해주세요."))

    @ExceptionHandler(MaxUploadSizeExceededException::class)
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    fun tooLarge() = mapOf("message" to "이미지는 8MB 이하로 업로드해주세요.")

    @ExceptionHandler(ImageUploadFailedException::class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    fun uploadFailed() = mapOf("message" to "이미지 업로드에 실패했습니다. 다시 시도해주세요.")
}
