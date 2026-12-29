package org.ieeehongik.backend.domain.file.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ImageUploadCompleteRequest(
    @NotBlank
        @Pattern(
            regexp =
                "images/pending/[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}\\.(jpg|png|webp)")
        String objectKey) {}
