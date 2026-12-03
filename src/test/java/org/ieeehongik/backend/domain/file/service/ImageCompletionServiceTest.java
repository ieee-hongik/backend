package org.ieeehongik.backend.domain.file.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import org.ieeehongik.backend.domain.file.exception.FileException;
import org.ieeehongik.backend.global.config.S3Properties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

class ImageCompletionServiceTest {
  private static final String KEY = "images/pending/12345678-1234-1234-1234-123456789abc.png";
  private static final String READY = "images/ready/12345678-1234-1234-1234-123456789abc.png";
  private S3Client s3;
  private ImageCompletionService service;
  private byte[] png;
  private Map<String, String> metadata;

  @BeforeEach
  void setup() throws Exception {
    s3 = mock(S3Client.class);
    service =
        new ImageCompletionService(
            s3,
            new S3Properties("ap-northeast-2", "test-bucket", "https://example.com/", 300),
            new ImageContentValidator());
    var output = new ByteArrayOutputStream();
    ImageIO.write(new BufferedImage(2, 3, BufferedImage.TYPE_INT_RGB), "png", output);
    png = output.toByteArray();
    metadata = ImageUploadMetadata.pending("alice", png.length);
    when(s3.headObject(any(HeadObjectRequest.class))).thenReturn(head(png.length, metadata));
    when(s3.getObject(any(GetObjectRequest.class))).thenAnswer(invocation -> stream(png, metadata));
  }

  private HeadObjectResponse head(long length, Map<String, String> meta) {
    return HeadObjectResponse.builder()
        .contentLength(length)
        .contentType("image/png")
        .metadata(meta)
        .eTag("etag-one")
        .build();
  }

  private ResponseInputStream<GetObjectResponse> stream(byte[] bytes, Map<String, String> meta) {
    return new ResponseInputStream<>(
        GetObjectResponse.builder()
            .contentLength((long) bytes.length)
            .contentType("image/png")
            .metadata(meta)
            .eTag("etag-one")
            .build(),
        AbortableInputStream.create(new ByteArrayInputStream(bytes)));
  }

  @Test
  void promotesOnlyDecodedBytesAndPinsThePendingSnapshot() throws Exception {
    var response = service.complete(KEY, "alice");
    assertEquals("READY", response.status());
    assertEquals(READY, response.objectKey());
    assertEquals("https://example.com/" + READY, response.imageUrl());
    assertEquals(2, response.width());
    assertEquals(3, response.height());
    var read = ArgumentCaptor.forClass(GetObjectRequest.class);
    verify(s3).getObject(read.capture());
    assertEquals("etag-one", read.getValue().ifMatch());
    var write = ArgumentCaptor.forClass(PutObjectRequest.class);
    var body = ArgumentCaptor.forClass(RequestBody.class);
    verify(s3).putObject(write.capture(), body.capture());
    assertEquals("*", write.getValue().ifNoneMatch());
    assertEquals(READY, write.getValue().key());
    assertEquals("image/png", write.getValue().contentType());
    assertEquals("READY", write.getValue().metadata().get("status"));
    try (var input = body.getValue().contentStreamProvider().newStream()) {
      assertEquals(3, ImageIO.read(input).getHeight());
    }
    verify(s3, never()).deleteObject(any(DeleteObjectRequest.class));
  }

  @Test
  void rejectsAnotherUserBeforeDownloading() {
    assertStatus(403, () -> service.complete(KEY, "bob"));
    verify(s3, never()).getObject(any(GetObjectRequest.class));
    verifyNoWrites();
  }

  @Test
  void rejectsLegacyUploadsWithoutSignedMetadata() {
    when(s3.headObject(any(HeadObjectRequest.class))).thenReturn(head(png.length, Map.of()));
    assertStatus(403, () -> service.complete(KEY, "alice"));
    verifyNoWrites();
  }

  @Test
  void rejectsOversizedObjectsBeforeDownload() {
    long size = ImageContentValidator.MAX_UPLOAD_BYTES + 1L;
    when(s3.headObject(any(HeadObjectRequest.class)))
        .thenReturn(head(size, ImageUploadMetadata.pending("alice", size)));
    assertStatus(422, () -> service.complete(KEY, "alice"));
    verify(s3, never()).getObject(any(GetObjectRequest.class));
    verifyNoWrites();
  }

  @Test
  void rejectsDeclaredSizeMismatch() {
    when(s3.headObject(any(HeadObjectRequest.class))).thenReturn(head(png.length + 1L, metadata));
    assertStatus(422, () -> service.complete(KEY, "alice"));
    verifyNoWrites();
  }

  @Test
  void rejectsMissingSizeMetadata() {
    when(s3.headObject(any(HeadObjectRequest.class)))
        .thenReturn(
            head(png.length, Map.of("upload-owner", ImageUploadMetadata.ownerHash("alice"))));
    assertStatus(422, () -> service.complete(KEY, "alice"));
    verifyNoWrites();
  }

  @Test
  void rejectsChangedMetadataBetweenHeadAndGet() {
    var changed = new HashMap<>(metadata);
    changed.put("declared-size", "1");
    when(s3.getObject(any(GetObjectRequest.class))).thenAnswer(invocation -> stream(png, changed));
    assertStatus(409, () -> service.complete(KEY, "alice"));
    verifyNoWrites();
  }

  @Test
  void boundsActualDownloadEvenIfMetadataLies() {
    when(s3.getObject(any(GetObjectRequest.class)))
        .thenAnswer(
            invocation -> stream(new byte[ImageContentValidator.MAX_UPLOAD_BYTES + 10], metadata));
    assertStatus(422, () -> service.complete(KEY, "alice"));
    verifyNoWrites();
  }

  @Test
  void rejectsNonImageBytes() {
    png = new byte[] {1, 2, 3};
    metadata = ImageUploadMetadata.pending("alice", png.length);
    when(s3.headObject(any(HeadObjectRequest.class))).thenReturn(head(png.length, metadata));
    assertStatus(422, () -> service.complete(KEY, "alice"));
    verifyNoWrites();
  }

  @Test
  void cannotCompleteArbitraryOrReadyKeys() {
    for (String key :
        new String[] {
          "images/ready/a.png", "../secret", "test.jpg", "images/pending/not-uuid.png"
        }) {
      assertStatus(400, () -> service.complete(key, "alice"));
    }
    verifyNoInteractions(s3);
  }

  @Test
  void repeatsReturnExistingResultWithoutOverwriting() {
    when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
        .thenThrow(S3Exception.builder().statusCode(412).build());
    var readyMeta =
        Map.of(
            "upload-owner",
            ImageUploadMetadata.ownerHash("alice"),
            "source-key",
            KEY,
            "status",
            "READY",
            "width",
            "7",
            "height",
            "8");
    when(s3.headObject(any(HeadObjectRequest.class)))
        .thenAnswer(
            invocation -> {
              HeadObjectRequest request = invocation.getArgument(0);
              return head(png.length, request.key().equals(READY) ? readyMeta : metadata);
            });
    var response = service.complete(KEY, "alice");
    assertEquals(7, response.width());
    assertEquals(8, response.height());
    verify(s3, times(1)).putObject(any(PutObjectRequest.class), any(RequestBody.class));
  }

  @Test
  void doesNotAcceptExistingReadyObjectFromAnotherOwner() {
    when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
        .thenThrow(S3Exception.builder().statusCode(412).build());
    when(s3.headObject(any(HeadObjectRequest.class)))
        .thenAnswer(
            invocation -> {
              HeadObjectRequest request = invocation.getArgument(0);
              return head(
                  png.length,
                  request.key().equals(READY)
                      ? ImageUploadMetadata.pending("bob", png.length)
                      : metadata);
            });
    assertStatus(403, () -> service.complete(KEY, "alice"));
  }

  @Test
  void handlesMissingUploadAndChangedSnapshot() {
    when(s3.headObject(any(HeadObjectRequest.class)))
        .thenThrow(S3Exception.builder().statusCode(404).build());
    assertStatus(404, () -> service.complete(KEY, "alice"));
    when(s3.headObject(any(HeadObjectRequest.class))).thenReturn(head(png.length, metadata));
    when(s3.getObject(any(GetObjectRequest.class)))
        .thenThrow(S3Exception.builder().statusCode(412).build());
    assertStatus(409, () -> service.complete(KEY, "alice"));
    verifyNoWrites();
  }

  @Test
  void returnsUnavailableForStoragePermissionFailure() {
    when(s3.headObject(any(HeadObjectRequest.class)))
        .thenThrow(S3Exception.builder().statusCode(403).build());
    assertStatus(503, () -> service.complete(KEY, "alice"));
    verifyNoWrites();
  }

  private void verifyNoWrites() {
    verify(s3, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    verify(s3, never()).deleteObject(any(DeleteObjectRequest.class));
  }

  private void assertStatus(int code, Runnable action) {
    assertEquals(
        code, assertThrows(FileException.class, action::run).getErrorCode().getStatus().value());
  }
}
