package org.ieeehongik.backend.global.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import software.amazon.awssdk.services.s3.S3Client;

@Tag("aws-integration")
@SpringBootTest(classes = S3Config.class, properties = "app.s3.enabled=true")
class S3ConnectionIntegrationTest {

  @Autowired private S3Client s3Client;

  @Autowired private S3Properties properties;

  @Test
  void readsExistingObjectMetadataUsingConfiguredCredentials() {
    String objectKey = System.getenv("S3_TEST_OBJECT_KEY");
    assertTrue(objectKey != null && !objectKey.isBlank(), "Set S3_TEST_OBJECT_KEY explicitly");

    var response =
        s3Client.headObject(
            request ->
                request
                    .bucket(properties.bucket())
                    .key(objectKey)
                    .expectedBucketOwner("015454941458"));

    assertTrue(response.sdkHttpResponse().isSuccessful());
    assertTrue(response.contentLength() > 0, "The test image must not be empty");
    assertFalse(response.contentType() == null || response.contentType().isBlank());
  }
}
