package org.ieeehongik.backend.domain.file.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.ieeehongik.backend.domain.file.dto.ImageUploadCompleteRequest;
import org.ieeehongik.backend.domain.file.dto.ImageUploadCompleteResponse;
import org.ieeehongik.backend.domain.file.dto.ImageUploadUrlRequest;
import org.ieeehongik.backend.domain.file.dto.ImageUploadUrlResponse;
import org.ieeehongik.backend.domain.file.exception.FileErrorCode;
import org.ieeehongik.backend.domain.file.exception.FileException;
import org.ieeehongik.backend.domain.file.service.ImageCompletionService;
import org.ieeehongik.backend.domain.file.service.ImageUploadService;
import org.ieeehongik.backend.global.response.ApiResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/files/images")
@ConditionalOnProperty(prefix = "app.s3", name = "enabled", havingValue = "true")
public class ImageUploadController {
  private final ImageUploadService service;
  private final ImageCompletionService completionService;

  public ImageUploadController(
      ImageUploadService service, ImageCompletionService completionService) {
    this.service = service;
    this.completionService = completionService;
  }

  @PostMapping("/upload-url")
  public ResponseEntity<ApiResponse<ImageUploadUrlResponse>> createUploadUrl(
      HttpServletRequest servletRequest, @Valid @RequestBody ImageUploadUrlRequest request) {
    String userName = requireUploadUser(servletRequest);
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(ApiResponse.success(service.createUploadUrl(request, userName)));
  }

  @PostMapping("/complete")
  public ResponseEntity<ApiResponse<ImageUploadCompleteResponse>> completeUpload(
      HttpServletRequest servletRequest, @Valid @RequestBody ImageUploadCompleteRequest request) {
    String userName = requireUploadUser(servletRequest);
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(ApiResponse.success(completionService.complete(request.objectKey(), userName)));
  }

  private String requireUploadUser(HttpServletRequest request) {
    if (request.getUserPrincipal() == null
        || request.getUserPrincipal().getName() == null
        || request.getUserPrincipal().getName().isBlank()) {
      throw new FileException(FileErrorCode.AUTHENTICATION_REQUIRED);
    }
    if (!request.isUserInRole("ADMIN") && !request.isUserInRole("REPORTER")) {
      throw new FileException(FileErrorCode.UPLOAD_FORBIDDEN);
    }
    return request.getUserPrincipal().getName();
  }
}
