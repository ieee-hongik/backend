package org.ieeehongik.backend.domain.file;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import org.ieeehongik.backend.domain.file.dto.ImageUploadUrlRequest;
import org.ieeehongik.backend.domain.file.exception.FileException;
import org.ieeehongik.backend.domain.file.service.ImageCompletionService;
import org.ieeehongik.backend.domain.file.service.ImageContentValidator;
import org.ieeehongik.backend.domain.file.service.ImageUploadService;
import org.ieeehongik.backend.global.config.S3Config;
import org.ieeehongik.backend.global.config.S3Properties;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

@Tag("aws-upload-integration")
@EnabledIfEnvironmentVariable(named = "RUN_AWS_UPLOAD_TEST", matches = "true")
@SpringBootTest(
    classes = {
      S3Config.class,
      ImageUploadService.class,
      ImageCompletionService.class,
      ImageContentValidator.class
    },
    properties = "app.s3.enabled=true")
class ImageUploadAwsIntegrationTest {
  private static final String BUCKET = "ieee-hongik-images-dev-d01";
  private static final String OWNER_ACCOUNT = "015454941458";
  private static final String BASE_URL = "https://d289tp4r6tlxj5.cloudfront.net";

  @Autowired private ImageUploadService uploadService;
  @Autowired private ImageCompletionService completionService;
  @Autowired private S3Client s3;
  @Autowired private S3Properties properties;

  @Test
  @Timeout(value = 180, unit = TimeUnit.SECONDS, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
  void uploadsCompletesAndServesOnlyTheReadyImage() throws Throwable {
    // This test intentionally cannot target a production bucket or an arbitrary URL.
    assertEquals(BUCKET, properties.bucket(), "Use the designated development bucket only");
    assertEquals("ap-northeast-2", properties.region());
    assertEquals(BASE_URL, properties.imageBaseUrl().replaceAll("/+$", ""));
    s3.headBucket(
        HeadBucketRequest.builder().bucket(BUCKET).expectedBucketOwner(OWNER_ACCOUNT).build());

    String user = "aws-upload-integration-" + UUID.randomUUID();
    byte[] image = testImage();
    String pendingKey = null;
    String readyKey = null;
    Throwable primaryFailure = null;

    try (HttpClient http =
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build()) {
      var issued =
          uploadService.createUploadUrl(
              new ImageUploadUrlRequest("image/png", (long) image.length), user);
      pendingKey = issued.objectKey();
      assertTrue(pendingKey.matches("images/pending/[a-f0-9-]{36}\\.png"));
      readyKey = pendingKey.replace("images/pending/", "images/ready/");

      var preflight =
          http.send(
              HttpRequest.newBuilder(URI.create(issued.uploadUrl()))
                  .timeout(Duration.ofSeconds(30))
                  .header("Origin", "http://localhost:5173")
                  .header("Access-Control-Request-Method", "PUT")
                  .header(
                      "Access-Control-Request-Headers",
                      String.join(",", issued.requiredHeaders().keySet()))
                  .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                  .build(),
              HttpResponse.BodyHandlers.discarding());
      assertEquals(200, preflight.statusCode(), "S3 upload CORS preflight failed");
      assertEquals(
          "http://localhost:5173",
          preflight.headers().firstValue("Access-Control-Allow-Origin").orElse(""));
      String allowedHeaders =
          preflight
              .headers()
              .firstValue("Access-Control-Allow-Headers")
              .orElse("")
              .toLowerCase(java.util.Locale.ROOT);
      for (String header : issued.requiredHeaders().keySet()) {
        assertTrue(
            java.util.Arrays.stream(allowedHeaders.split(","))
                .map(String::trim)
                .anyMatch(value -> value.equalsIgnoreCase(header)),
            "Missing CORS header permission: " + header);
      }
      var deniedPreflight =
          http.send(
              HttpRequest.newBuilder(URI.create(issued.uploadUrl()))
                  .timeout(Duration.ofSeconds(30))
                  .header("Origin", "https://untrusted.example")
                  .header("Access-Control-Request-Method", "PUT")
                  .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                  .build(),
              HttpResponse.BodyHandlers.discarding());
      assertEquals(
          403, deniedPreflight.statusCode(), "S3 must reject an unconfigured frontend origin");
      // The client supplies the actual body length automatically, as browser Fetch does.
      // Neither a smaller body nor a body exceeding the 5 MiB limit may use this signature.
      for (int length : new int[] {image.length - 1, 5 * 1024 * 1024 + 1}) {
        var mismatched =
            HttpRequest.newBuilder(URI.create(issued.uploadUrl())).timeout(Duration.ofSeconds(30));
        issued
            .requiredHeaders()
            .forEach((name, values) -> values.forEach(value -> mismatched.header(name, value)));
        var rejected =
            http.send(
                mismatched.PUT(HttpRequest.BodyPublishers.ofByteArray(new byte[length])).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(403, rejected.statusCode(), "A mismatched body length must fail during PUT");
        assertEquals("SignatureDoesNotMatch", errorCode(rejected.body()));
        var missing = assertThrows(S3Exception.class, () -> head(issued.objectKey()));
        assertEquals(404, missing.statusCode(), "A rejected PUT must not create a pending object");
      }
      var upload =
          HttpRequest.newBuilder(URI.create(issued.uploadUrl())).timeout(Duration.ofSeconds(30));
      issued
          .requiredHeaders()
          .forEach((name, values) -> values.forEach(value -> upload.header(name, value)));
      var uploaded =
          http.send(
              upload.PUT(HttpRequest.BodyPublishers.ofByteArray(image)).build(),
              HttpResponse.BodyHandlers.ofString());
      assertEquals(
          200, uploaded.statusCode(), "Presigned S3 PUT failed: " + errorCode(uploaded.body()));
      assertEquals((long) image.length, head(pendingKey).contentLength());

      var denied =
          assertThrows(
              FileException.class,
              () -> completionService.complete(issued.objectKey(), user + "-other"));
      assertEquals(403, denied.getErrorCode().getStatus().value());

      var completed = completionService.complete(pendingKey, user);
      assertEquals(readyKey, completed.objectKey());
      assertEquals("READY", completed.status());
      assertEquals("image/png", completed.contentType());
      assertEquals(16, completed.width());
      assertEquals(12, completed.height());
      var beforeRepeat = head(readyKey);
      assertEquals(completed, completionService.complete(pendingKey, user));
      assertEquals(
          beforeRepeat.eTag(), head(readyKey).eTag(), "Repeat completion must not overwrite READY");

      // S3 owns an existing pending object. A denied CloudFront request therefore checks policy,
      // rather than merely trying an object that never existed.
      var pendingResponse =
          http.send(get(BASE_URL + "/" + pendingKey), HttpResponse.BodyHandlers.ofString());
      assertTrue(
          pendingResponse.statusCode() == 403 || pendingResponse.statusCode() == 404,
          "CloudFront exposes pending images: restrict its S3 policy to images/ready/*");

      var readyResponse =
          http.send(get(completed.imageUrl()), HttpResponse.BodyHandlers.ofByteArray());
      assertEquals(
          200,
          readyResponse.statusCode(),
          "CloudFront cannot read READY; check deployment and OAC policy");
      assertTrue(
          readyResponse.headers().firstValue("Content-Type").orElse("").startsWith("image/png"));
      assertEquals(completed.size(), readyResponse.body().length);
      var displayed = ImageIO.read(new ByteArrayInputStream(readyResponse.body()));
      assertNotNull(displayed);
      assertEquals(16, displayed.getWidth());
      assertEquals(12, displayed.getHeight());
      assertEquals(new Color(40, 120, 200).getRGB(), displayed.getRGB(0, 0));
      byte[] stored =
          s3.getObjectAsBytes(
                  GetObjectRequest.builder()
                      .bucket(BUCKET)
                      .key(readyKey)
                      .expectedBucketOwner(OWNER_ACCOUNT)
                      .build())
              .asByteArray();
      assertArrayEquals(
          stored, readyResponse.body(), "CloudFront must return the validated S3 image");
    } catch (Throwable failure) {
      primaryFailure = failure;
      throw failure;
    } finally {
      var cleanupFailures = new ArrayList<Throwable>();
      // Only exact, server-issued keys from this run may be removed; never list or delete a prefix.
      for (String key : new String[] {readyKey, pendingKey}) {
        if (key == null) {
          continue;
        }
        try {
          cleanup(key, user);
        } catch (Throwable failure) {
          cleanupFailures.add(
              new AssertionError("Cannot clean up this test's S3 object: " + key, failure));
        }
      }
      if (!cleanupFailures.isEmpty()) {
        if (primaryFailure != null) {
          cleanupFailures.forEach(primaryFailure::addSuppressed);
        } else {
          var cleanupError = new AssertionError("AWS checks passed but test object cleanup failed");
          cleanupFailures.forEach(cleanupError::addSuppressed);
          throw cleanupError;
        }
      }
    }
  }

  private String errorCode(String body) {
    // Report only the S3 error code, never the canonical request, signature or presigned URL.
    var matcher = java.util.regex.Pattern.compile("<Code>([^<]{1,100})</Code>").matcher(body);
    return matcher.find() ? matcher.group(1) : "unknown S3 response";
  }

  private HttpRequest get(String url) {
    return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30)).GET().build();
  }

  private software.amazon.awssdk.services.s3.model.HeadObjectResponse head(String key) {
    return s3.headObject(
        HeadObjectRequest.builder()
            .bucket(BUCKET)
            .key(key)
            .expectedBucketOwner(OWNER_ACCOUNT)
            .build());
  }

  private void cleanup(String key, String user) throws Exception {
    assertTrue(key.matches("images/(pending|ready)/[a-f0-9-]{36}\\.png"));
    try {
      var object = head(key);
      String ownerHash =
          HexFormat.of()
              .formatHex(
                  MessageDigest.getInstance("SHA-256")
                      .digest(user.getBytes(StandardCharsets.UTF_8)));
      assertEquals(
          ownerHash,
          object.metadata().get("upload-owner"),
          "Refusing to remove another user's object");
      var request =
          DeleteObjectRequest.builder().bucket(BUCKET).key(key).expectedBucketOwner(OWNER_ACCOUNT);
      // If versioning is enabled, remove the exact generated version rather than creating a delete
      // marker.
      if (object.versionId() != null) {
        request.versionId(object.versionId());
      }
      s3.deleteObject(request.build());
    } catch (S3Exception exception) {
      if (exception.statusCode() != 404) {
        throw exception;
      }
    }
  }

  private byte[] testImage() throws Exception {
    var image = new BufferedImage(16, 12, BufferedImage.TYPE_INT_RGB);
    for (int y = 0; y < image.getHeight(); y++) {
      for (int x = 0; x < image.getWidth(); x++) {
        image.setRGB(x, y, new Color(40, 120, 200).getRGB());
      }
    }
    var output = new ByteArrayOutputStream();
    assertTrue(ImageIO.write(image, "PNG", output));
    return output.toByteArray();
  }
}
