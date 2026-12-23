package org.ieeehongik.backend.domain.file.dto;

public record ImageUploadCompleteResponse(
    String objectKey,
    String imageUrl,
    String status,
    String contentType,
    long size,
    int width,
    int height) {}
