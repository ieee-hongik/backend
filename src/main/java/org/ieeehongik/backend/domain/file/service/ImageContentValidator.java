package org.ieeehongik.backend.domain.file.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class ImageContentValidator {
  public static final int MAX_UPLOAD_BYTES = 5 * 1024 * 1024;
  public static final int MAX_READY_BYTES = 10 * 1024 * 1024;
  private static final long MAX_PIXELS = 16_000_000L;
  private static final int MAX_DIMENSION = 8192;
  private static final Map<String, String> FORMATS =
      Map.of("JPEG", "image/jpeg", "PNG", "image/png", "WEBP", "image/webp");

  public record ValidatedImage(byte[] bytes, int width, int height) {}

  public ValidatedImage validateAndNormalize(byte[] bytes, String declaredContentType) {
    if (bytes.length == 0 || bytes.length > MAX_UPLOAD_BYTES) {
      throw invalid("Image exceeds allowed input size");
    }
    try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
      var readers = ImageIO.getImageReaders(input);
      if (!readers.hasNext()) {
        throw invalid("File is not a supported image");
      }
      ImageReader reader = readers.next();
      try {
        reader.setInput(input, false, true);
        String actualContentType = FORMATS.get(reader.getFormatName().toUpperCase(Locale.ROOT));
        if (actualContentType == null || !actualContentType.equals(declaredContentType)) {
          throw invalid("Image content does not match declared type");
        }
        int width = reader.getWidth(0);
        int height = reader.getHeight(0);
        if (width < 1
            || height < 1
            || width > MAX_DIMENSION
            || height > MAX_DIMENSION
            || (long) width * height > MAX_PIXELS) {
          throw invalid("Image dimensions exceed allowed limits");
        }
        if (reader.getNumImages(true) != 1) {
          throw invalid("Animated or multi-frame images are not supported");
        }
        BufferedImage decoded = reader.read(0);
        if (decoded == null) {
          throw invalid("Image cannot be decoded");
        }
        // Re-encode pixels only: uploaded metadata and trailing payload are not published.
        var normalized = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var graphics = normalized.createGraphics();
        try {
          graphics.drawImage(decoded, 0, 0, null);
        } finally {
          graphics.dispose();
          decoded.flush();
        }
        var output = new ByteArrayOutputStream();
        try {
          if (!ImageIO.write(normalized, "PNG", new LimitedOutputStream(output))) {
            throw invalid("PNG encoder unavailable");
          }
        } finally {
          normalized.flush();
        }
        return new ValidatedImage(output.toByteArray(), width, height);
      } finally {
        reader.dispose();
      }
    } catch (IOException | IllegalArgumentException | IndexOutOfBoundsException exception) {
      throw invalid("Invalid or oversized image content");
    }
  }

  private static ResponseStatusException invalid(String message) {
    return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, message);
  }

  private static class LimitedOutputStream extends OutputStream {
    private final ByteArrayOutputStream target;

    LimitedOutputStream(ByteArrayOutputStream target) {
      this.target = target;
    }

    @Override
    public void write(int value) throws IOException {
      ensureCapacity(1);
      target.write(value);
    }

    @Override
    public void write(byte[] bytes, int offset, int length) throws IOException {
      ensureCapacity(length);
      target.write(bytes, offset, length);
    }

    private void ensureCapacity(int length) throws IOException {
      if ((long) target.size() + length > MAX_READY_BYTES) {
        throw new IOException("Normalized image exceeds allowed output size");
      }
    }
  }
}
