package org.ieeehongik.backend.domain.file;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.ieeehongik.backend.domain.file.controller.ImageUploadController;
import org.ieeehongik.backend.domain.file.exception.FileErrorCode;
import org.ieeehongik.backend.domain.file.exception.FileException;
import org.ieeehongik.backend.domain.file.service.ImageCompletionService;
import org.ieeehongik.backend.domain.file.service.ImageUploadService;
import org.ieeehongik.backend.global.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ImageCommonResponseTest {
  @Test
  void exposesOnlyFixedCommonErrorsForEveryStorageFailure() throws Exception {
    String key = "images/pending/12345678-1234-1234-1234-123456789abc.png";
    for (FileErrorCode error :
        new FileErrorCode[] {
          FileErrorCode.IMAGE_NOT_FOUND,
          FileErrorCode.UPLOAD_CONFLICT,
          FileErrorCode.INVALID_IMAGE,
          FileErrorCode.STORAGE_UNAVAILABLE
        }) {
      var completion = mock(ImageCompletionService.class);
      when(completion.complete(key, "42")).thenThrow(new FileException(error));
      var mvc =
          MockMvcBuilders.standaloneSetup(
                  new ImageUploadController(mock(ImageUploadService.class), completion))
              .setControllerAdvice(new GlobalExceptionHandler())
              .build();
      mvc.perform(
              post("/api/v1/files/images/complete")
                  .principal(() -> "42")
                  .with(
                      request -> {
                        request.addUserRole("ADMIN");
                        return request;
                      })
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"objectKey\":\"" + key + "\"}"))
          .andExpect(status().is(error.getStatus().value()))
          .andExpect(jsonPath("$.success").value(false))
          .andExpect(jsonPath("$.error.code").value(error.getCode()))
          .andExpect(jsonPath("$.error.message").value(error.getMessage()));
    }
  }

  @Test
  void authenticationAndValidationUseTheCommonEnvelope() throws Exception {
    var mvc =
        MockMvcBuilders.standaloneSetup(
                new ImageUploadController(
                    mock(ImageUploadService.class), mock(ImageCompletionService.class)))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    mvc.perform(
            post("/api/v1/files/images/upload-url")
                .header("X-User-Id", "42")
                .header("X-Role", "ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"contentType\":\"image/png\",\"size\":100}"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("AUTHENTICATION_REQUIRED"));
    mvc.perform(
            post("/api/v1/files/images/upload-url")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"contentType\":\"image/png\",\"size\":0}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }
}
