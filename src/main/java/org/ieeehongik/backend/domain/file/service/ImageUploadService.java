package org.ieeehongik.backend.domain.file.service;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.ieeehongik.backend.domain.file.dto.ImageUploadUrlRequest;
import org.ieeehongik.backend.domain.file.dto.ImageUploadUrlResponse;
import org.ieeehongik.backend.domain.file.exception.FileErrorCode;
import org.ieeehongik.backend.domain.file.exception.FileException;
import org.ieeehongik.backend.global.config.S3Properties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

@Service
@ConditionalOnProperty(prefix = "app.s3", name = "enabled", havingValue = "true")
public class ImageUploadService {
  private static final Map<String, String> EXTENSIONS =
      Map.of("image/jpeg", "jpg", "image/png", "png", "image/webp", "webp");

  private final S3Presigner presigner;
  private final S3Properties properties;

  public ImageUploadService(S3Presigner presigner, S3Properties properties) {
    this.presigner = presigner;
    this.properties = properties;
  }

  public ImageUploadUrlResponse createUploadUrl(ImageUploadUrlRequest request, String userName) {
    String extension = EXTENSIONS.get(request.contentType());
    if (extension == null) {
      throw new FileException(FileErrorCode.INVALID_UPLOAD_REQUEST);
    }
    if (request.size() == null || request.size() <= 0 || request.size() > 5 * 1024 * 1024) {
      throw new FileException(FileErrorCode.INVALID_UPLOAD_REQUEST);
    }
    String objectKey = "images/pending/" + UUID.randomUUID() + "." + extension;
    var objectRequest =
        PutObjectRequest.builder()
            .bucket(properties.bucket())
            .key(objectKey)
            .contentType(request.contentType())
            .contentLength(request.size())
            .metadata(ImageUploadMetadata.pending(userName, request.size()))
            .build();
    try {
      var signed =
          presigner.presignPutObject(
              PutObjectPresignRequest.builder()
                  .signatureDuration(Duration.ofSeconds(properties.uploadUrlTtlSeconds()))
                  .putObjectRequest(objectRequest)
                  .build());
      Map<String, List<String>> headers = new LinkedHashMap<>();
      signed
          .signedHeaders()
          .forEach(
              (name, values) -> {
                if (!name.equalsIgnoreCase("host") && !name.equalsIgnoreCase("content-length")) {
                  headers.put(
                      name.equalsIgnoreCase("content-type") ? "Content-Type" : name,
                      List.copyOf(values));
                }
              });
      headers.put("Content-Type", List.of(request.contentType()));
      return new ImageUploadUrlResponse(
          objectKey,
          signed.url().toExternalForm(),
          "PUT",
          Map.copyOf(headers),
          signed.expiration());
    } catch (SdkException exception) {
      throw new FileException(FileErrorCode.STORAGE_UNAVAILABLE);
    }
  }
}
