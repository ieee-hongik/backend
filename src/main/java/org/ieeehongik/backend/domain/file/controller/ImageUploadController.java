package org.ieeehongik.backend.domain.file.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.ieeehongik.backend.domain.file.dto.ImageUploadCompleteRequest;
import org.ieeehongik.backend.domain.file.dto.ImageUploadCompleteResponse;
import org.ieeehongik.backend.domain.file.dto.ImageUploadUrlRequest;
import org.ieeehongik.backend.domain.file.dto.ImageUploadUrlResponse;
import org.ieeehongik.backend.domain.file.service.ImageCompletionService;
import org.ieeehongik.backend.domain.file.service.ImageUploadService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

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
  public ResponseEntity<ImageUploadUrlResponse> createUploadUrl(
      HttpServletRequest servletRequest, @Valid @RequestBody ImageUploadUrlRequest request) {
    String userName = requireUploadUser(servletRequest);
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(service.createUploadUrl(request, userName));
  }

  @PostMapping("/complete")
  public ResponseEntity<ImageUploadCompleteResponse> completeUpload(
      HttpServletRequest servletRequest, @Valid @RequestBody ImageUploadCompleteRequest request) {
    String userName = requireUploadUser(servletRequest);
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(completionService.complete(request.objectKey(), userName));
  }

  private String requireUploadUser(HttpServletRequest request) {
    if (request.getUserPrincipal() == null
        || request.getUserPrincipal().getName() == null
        || request.getUserPrincipal().getName().isBlank()) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
    }
    if (!request.isUserInRole("ADMIN") && !request.isUserInRole("REPORTER")) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Image upload permission required");
    }
    return request.getUserPrincipal().getName();
  }
}
