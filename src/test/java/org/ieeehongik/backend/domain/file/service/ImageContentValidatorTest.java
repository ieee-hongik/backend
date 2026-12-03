package org.ieeehongik.backend.domain.file.service;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class ImageContentValidatorTest {
  private final ImageContentValidator validator = new ImageContentValidator();

  private byte[] image(String format) throws Exception {
    var output = new ByteArrayOutputStream();
    assertTrue(ImageIO.write(new BufferedImage(2, 3, BufferedImage.TYPE_INT_RGB), format, output));
    return output.toByteArray();
  }

  @Test
  void normalizesPngAndJpegAndRemovesTrailingPayload() throws Exception {
    for (String format : new String[] {"png", "jpeg"}) {
      byte[] original = image(format);
      byte[] suffix = "<script>test</script>".getBytes(StandardCharsets.UTF_8);
      byte[] withSuffix = Arrays.copyOf(original, original.length + suffix.length);
      System.arraycopy(suffix, 0, withSuffix, original.length, suffix.length);
      var result = validator.validateAndNormalize(withSuffix, "image/" + format);
      assertEquals(2, result.width());
      assertEquals(3, result.height());
      assertEquals(3, ImageIO.read(new ByteArrayInputStream(result.bytes())).getHeight());
      assertFalse(new String(result.bytes(), StandardCharsets.ISO_8859_1).contains("<script>"));
      assertEquals((byte) 0x89, result.bytes()[0]);
    }
  }

  @Test
  void decodesARealWebpImage() {
    byte[] webp =
        Base64.getDecoder().decode("UklGRiIAAABXRUJQVlA4IBYAAAAwAQCdASoBAAEADsD+JaQAA3AAAAAA");
    var result = validator.validateAndNormalize(webp, "image/webp");
    assertEquals(1, result.width());
    assertEquals(1, result.height());
  }

  @Test
  void rejectsDisguisedCorruptEmptyAndOversizedFiles() throws Exception {
    assertThrows(
        ResponseStatusException.class,
        () -> validator.validateAndNormalize(image("png"), "image/jpeg"));
    assertThrows(
        ResponseStatusException.class,
        () -> validator.validateAndNormalize(new byte[0], "image/png"));
    assertThrows(
        ResponseStatusException.class,
        () -> validator.validateAndNormalize(new byte[] {1, 2, 3}, "image/png"));
    assertThrows(
        ResponseStatusException.class,
        () ->
            validator.validateAndNormalize("<svg/>".getBytes(StandardCharsets.UTF_8), "image/png"));
    assertThrows(
        ResponseStatusException.class,
        () ->
            validator.validateAndNormalize(
                new byte[ImageContentValidator.MAX_UPLOAD_BYTES + 1], "image/png"));
    byte[] corrupt = Arrays.copyOf(image("png"), 40);
    assertThrows(
        ResponseStatusException.class, () -> validator.validateAndNormalize(corrupt, "image/png"));
  }

  @Test
  void rejectsHugeDimensionsBeforeAllocatingPixelBuffer() throws Exception {
    byte[] png = image("png");
    ByteBuffer.wrap(png, 16, 4).putInt(100_000);
    var crc = new CRC32();
    crc.update(png, 12, 17);
    ByteBuffer.wrap(png, 29, 4).putInt((int) crc.getValue());
    var error =
        assertThrows(
            ResponseStatusException.class, () -> validator.validateAndNormalize(png, "image/png"));
    assertEquals(422, error.getStatusCode().value());
  }
}
