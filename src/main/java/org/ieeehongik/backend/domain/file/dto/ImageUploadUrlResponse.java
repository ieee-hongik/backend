package org.ieeehongik.backend.domain.file.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record ImageUploadUrlResponse(
    String objectKey,
    String uploadUrl,
    String method,
    Map<String, List<String>> requiredHeaders,
    Instant expiresAt) {}
