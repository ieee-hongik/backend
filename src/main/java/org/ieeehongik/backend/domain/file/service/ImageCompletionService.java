package org.ieeehongik.backend.domain.file.service;

import java.io.IOException;
import java.util.Map;
import java.util.regex.Pattern;
import org.ieeehongik.backend.domain.file.dto.ImageUploadCompleteResponse;
import org.ieeehongik.backend.global.config.S3Properties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

@Service
@ConditionalOnProperty(prefix = "app.s3", name = "enabled", havingValue = "true")
public class ImageCompletionService {
  private static final Pattern PENDING_KEY =
      Pattern.compile(
          "images/pending/([a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12})\\.(jpg|png|webp)");
  private static final Map<String, String> CONTENT_TYPES =
      Map.of("jpg", "image/jpeg", "png", "image/png", "webp", "image/webp");

  private final S3Client s3;
  private final S3Properties properties;
  private final ImageContentValidator validator;

  public ImageCompletionService(
      S3Client s3, S3Properties properties, ImageContentValidator validator) {
    this.s3 = s3;
    this.properties = properties;
    this.validator = validator;
  }

  public ImageUploadCompleteResponse complete(String objectKey, String userName) {
    var matcher = PENDING_KEY.matcher(objectKey == null ? "" : objectKey);
    if (!matcher.matches()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid pending image key");
    }
    String expectedType = CONTENT_TYPES.get(matcher.group(2));
    String readyKey = "images/ready/" + matcher.group(1) + ".png";
    try {
      var head = s3.headObject(headRequest(objectKey));
      ImageUploadMetadata.requireOwner(head.metadata(), userName);
      long expectedSize = declaredSize(head.metadata());
      if (!expectedType.equals(head.contentType())
          || head.contentLength() == null
          || head.contentLength() != expectedSize
          || expectedSize < 1
          || expectedSize > ImageContentValidator.MAX_UPLOAD_BYTES) {
        throw invalid("Uploaded image type or size does not match its signed declaration");
      }
      if (head.eTag() == null || head.eTag().isBlank()) {
        throw unavailable();
      }
      byte[] bytes;
      try (var stream =
          s3.getObject(
              GetObjectRequest.builder()
                  .bucket(properties.bucket())
                  .key(objectKey)
                  .ifMatch(head.eTag())
                  .build())) {
        try {
          ImageUploadMetadata.requireOwner(stream.response().metadata(), userName);
          if (!head.metadata().equals(stream.response().metadata())
              || !expectedType.equals(stream.response().contentType())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT, "Upload changed; retry completion");
          }
          bytes = stream.readNBytes(ImageContentValidator.MAX_UPLOAD_BYTES + 1);
          if (bytes.length != expectedSize) {
            throw invalid("Uploaded image size does not match its signed declaration");
          }
        } finally {
          stream.abort();
        }
      }
      var image = validator.validateAndNormalize(bytes, expectedType);
      var metadata =
          Map.of(
              "upload-owner", ImageUploadMetadata.ownerHash(userName),
              "source-key", objectKey,
              "status", "READY",
              "width", Integer.toString(image.width()),
              "height", Integer.toString(image.height()));
      try {
        s3.putObject(
            PutObjectRequest.builder()
                .bucket(properties.bucket())
                .key(readyKey)
                .contentType("image/png")
                .metadata(metadata)
                .ifNoneMatch("*")
                .build(),
            RequestBody.fromBytes(image.bytes()));
      } catch (S3Exception exception) {
        if (exception.statusCode() != 412) {
          throw exception;
        }
        // A previous/concurrent completion won. Return its immutable result, never overwrite it.
        return existingResult(readyKey, objectKey, userName);
      }
      return result(readyKey, image.bytes().length, image.width(), image.height());
    } catch (S3Exception exception) {
      if (exception.statusCode() == 404) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Uploaded image not found");
      }
      if (exception.statusCode() == 409 || exception.statusCode() == 412) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Upload changed; retry completion");
      }
      throw unavailable();
    } catch (SdkException | IOException exception) {
      throw unavailable();
    }
  }

  private ImageUploadCompleteResponse existingResult(String key, String source, String userName) {
    var existing = s3.headObject(headRequest(key));
    ImageUploadMetadata.requireOwner(existing.metadata(), userName);
    if (!source.equals(existing.metadata().get("source-key"))
        || !"READY".equals(existing.metadata().get("status"))
        || !"image/png".equals(existing.contentType())
        || existing.contentLength() == null
        || existing.contentLength() < 1
        || existing.contentLength() > ImageContentValidator.MAX_READY_BYTES) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Existing image does not match this upload");
    }
    try {
      int width = Integer.parseInt(existing.metadata().get("width"));
      int height = Integer.parseInt(existing.metadata().get("height"));
      if (width < 1 || height < 1) {
        throw new NumberFormatException();
      }
      return result(key, existing.contentLength(), width, height);
    } catch (NumberFormatException exception) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Existing image metadata is invalid");
    }
  }

  private HeadObjectRequest headRequest(String key) {
    return HeadObjectRequest.builder().bucket(properties.bucket()).key(key).build();
  }

  private long declaredSize(Map<String, String> metadata) {
    try {
      return Long.parseLong(metadata.get("declared-size"));
    } catch (NumberFormatException exception) {
      throw invalid("Missing signed image size");
    }
  }

  private ImageUploadCompleteResponse result(String key, long size, int width, int height) {
    String baseUrl = properties.imageBaseUrl().replaceAll("/+$", "");
    return new ImageUploadCompleteResponse(
        key, baseUrl + "/" + key, "READY", "image/png", size, width, height);
  }

  private static ResponseStatusException invalid(String message) {
    return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, message);
  }

  private static ResponseStatusException unavailable() {
    return new ResponseStatusException(
        HttpStatus.SERVICE_UNAVAILABLE, "Image storage temporarily unavailable");
  }
}
