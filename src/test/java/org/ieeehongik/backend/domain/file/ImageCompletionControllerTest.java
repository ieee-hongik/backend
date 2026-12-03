package org.ieeehongik.backend.domain.file;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.ieeehongik.backend.domain.file.controller.ImageUploadController;
import org.ieeehongik.backend.domain.file.dto.ImageUploadCompleteResponse;
import org.ieeehongik.backend.domain.file.service.ImageCompletionService;
import org.ieeehongik.backend.domain.file.service.ImageUploadService;
import org.ieeehongik.backend.global.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ImageCompletionControllerTest {
  private static final String KEY = "images/pending/12345678-1234-1234-1234-123456789abc.png";

  @Test
  void blocksAnonymousAndOrdinaryUsers() throws Exception {
    var service = mock(ImageCompletionService.class);
    var mvc =
        MockMvcBuilders.standaloneSetup(
                new ImageUploadController(mock(ImageUploadService.class), service))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    String json = "{\"objectKey\":\"" + KEY + "\"}";
    mvc.perform(
            post("/api/v1/files/images/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
        .andExpect(status().isUnauthorized());
    mvc.perform(
            post("/api/v1/files/images/complete")
                .principal(() -> "alice")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
        .andExpect(status().isForbidden());
    verifyNoInteractions(service);
  }

  @Test
  void bindsOwnershipToPrincipalAndReturnsReadyResult() throws Exception {
    var service = mock(ImageCompletionService.class);
    when(service.complete(KEY, "alice"))
        .thenReturn(
            new ImageUploadCompleteResponse(
                "images/ready/x.png",
                "https://example.com/images/ready/x.png",
                "READY",
                "image/png",
                100,
                2,
                3));
    var mvc =
        MockMvcBuilders.standaloneSetup(
                new ImageUploadController(mock(ImageUploadService.class), service))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    mvc.perform(
            post("/api/v1/files/images/complete")
                .principal(() -> "alice")
                .with(
                    request -> {
                      request.addUserRole("REPORTER");
                      return request;
                    })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"objectKey\":\"" + KEY + "\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("READY"))
        .andExpect(header().string("Cache-Control", "no-store"));
    verify(service).complete(KEY, "alice");
  }

  @Test
  void rejectsInvalidKeyBeforeStorageAccess() throws Exception {
    var service = mock(ImageCompletionService.class);
    var mvc =
        MockMvcBuilders.standaloneSetup(
                new ImageUploadController(mock(ImageUploadService.class), service))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    mvc.perform(
            post("/api/v1/files/images/complete")
                .principal(() -> "alice")
                .with(
                    request -> {
                      request.addUserRole("ADMIN");
                      return request;
                    })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"objectKey\":\"../secret\"}"))
        .andExpect(status().isBadRequest());
    verifyNoInteractions(service);
  }
}
