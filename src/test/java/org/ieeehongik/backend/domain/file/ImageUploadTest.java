package org.ieeehongik.backend.domain.file;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import org.ieeehongik.backend.domain.file.controller.ImageUploadController;
import org.ieeehongik.backend.domain.file.dto.ImageUploadUrlRequest;
import org.ieeehongik.backend.domain.file.exception.FileException;
import org.ieeehongik.backend.domain.file.service.ImageCompletionService;
import org.ieeehongik.backend.domain.file.service.ImageUploadService;
import org.ieeehongik.backend.global.config.S3Properties;
import org.ieeehongik.backend.global.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

class ImageUploadTest {
  private S3Presigner testPresigner() {
    return S3Presigner.builder()
        .region(Region.AP_NORTHEAST_2)
        .credentialsProvider(
            StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
        .build();
  }

  @Test
  void signsUniquePendingKeysAndContentTypeWithoutNetworkCalls() {
    try (var presigner = testPresigner()) {
      var service =
          new ImageUploadService(
              presigner,
              new S3Properties("ap-northeast-2", "test-bucket", "https://example.com", 300));
      var first = service.createUploadUrl(new ImageUploadUrlRequest("image/jpeg", 100L), "admin");
      var second = service.createUploadUrl(new ImageUploadUrlRequest("image/jpeg", 100L), "admin");
      assertNotEquals(first.objectKey(), second.objectKey());
      assertTrue(first.objectKey().matches("images/pending/[a-f0-9-]+\\.jpg"));
      assertEquals("PUT", first.method());
      assertEquals("image/jpeg", first.requiredHeaders().get("Content-Type").getFirst());
      assertEquals(
          1L,
          first.requiredHeaders().keySet().stream()
              .filter(name -> name.equalsIgnoreCase("content-type"))
              .count());
      assertTrue(first.uploadUrl().contains("X-Amz-Expires=300"));
      assertTrue(first.uploadUrl().contains("content-type"));
      String decodedUrl =
          java.net.URLDecoder.decode(first.uploadUrl(), java.nio.charset.StandardCharsets.UTF_8);
      assertTrue(decodedUrl.contains("X-Amz-SignedHeaders=content-length;"));
      assertTrue(
          first.requiredHeaders().keySet().stream()
              .noneMatch(
                  name ->
                      name.equalsIgnoreCase("host") || name.equalsIgnoreCase("content-length")));
      assertTrue(first.requiredHeaders().containsKey("x-amz-meta-upload-owner"));
      assertEquals("100", first.requiredHeaders().get("x-amz-meta-declared-size").getFirst());
      assertNotEquals("admin", first.requiredHeaders().get("x-amz-meta-upload-owner").getFirst());
      assertTrue(Duration.between(java.time.Instant.now(), first.expiresAt()).getSeconds() > 290);
      assertThrows(
          FileException.class,
          () -> service.createUploadUrl(new ImageUploadUrlRequest("image/svg+xml", 100L), "admin"));
      assertThrows(
          FileException.class,
          () -> service.createUploadUrl(new ImageUploadUrlRequest("image/png", 5242881L), "admin"));
      assertThrows(
          FileException.class,
          () -> service.createUploadUrl(new ImageUploadUrlRequest("image/png", 0L), "admin"));
    }
  }

  @Test
  void preventsAnonymousAndOrdinaryUsersFromSigning() throws Exception {
    var service = mock(ImageUploadService.class);
    var mvc =
        MockMvcBuilders.standaloneSetup(
                new ImageUploadController(service, mock(ImageCompletionService.class)))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    String json = "{\"contentType\":\"image/png\",\"size\":100}";
    mvc.perform(
            post("/api/v1/files/images/upload-url")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
        .andExpect(status().isUnauthorized());
    mvc.perform(
            post("/api/v1/files/images/upload-url")
                .principal(() -> "user")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
        .andExpect(status().isForbidden());
    verifyNoInteractions(service);
  }

  @Test
  void permitsAdminAndRejectsInvalidInput() throws Exception {
    var service = mock(ImageUploadService.class);
    var mvc =
        MockMvcBuilders.standaloneSetup(
                new ImageUploadController(service, mock(ImageCompletionService.class)))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    mvc.perform(
            post("/api/v1/files/images/upload-url")
                .principal(() -> "admin")
                .with(
                    request -> {
                      request.addUserRole("ADMIN");
                      return request;
                    })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"contentType\":\"image/png\",\"size\":100}"))
        .andExpect(status().isOk());
    verify(service).createUploadUrl(new ImageUploadUrlRequest("image/png", 100L), "admin");
    mvc.perform(
            post("/api/v1/files/images/upload-url")
                .principal(() -> "admin")
                .with(
                    request -> {
                      request.addUserRole("ADMIN");
                      return request;
                    })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"contentType\":\"image/png\",\"size\":-1}"))
        .andExpect(status().isBadRequest());
    verifyNoMoreInteractions(service);
  }
}
