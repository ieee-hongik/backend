package org.ieeehongik.backend.domain.file.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import org.ieeehongik.backend.domain.file.exception.FileErrorCode;
import org.ieeehongik.backend.domain.file.exception.FileException;

final class ImageUploadMetadata {
  private ImageUploadMetadata() {}

  static Map<String, String> pending(String userName, long size) {
    return Map.of("upload-owner", ownerHash(userName), "declared-size", Long.toString(size));
  }

  static String ownerHash(String userName) {
    if (userName == null || userName.isBlank()) {
      throw new FileException(FileErrorCode.AUTHENTICATION_REQUIRED);
    }
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(userName.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 unavailable", exception);
    }
  }

  static void requireOwner(Map<String, String> metadata, String userName) {
    if (!ownerHash(userName).equals(metadata.get("upload-owner"))) {
      throw new FileException(FileErrorCode.UPLOAD_FORBIDDEN);
    }
  }
}
