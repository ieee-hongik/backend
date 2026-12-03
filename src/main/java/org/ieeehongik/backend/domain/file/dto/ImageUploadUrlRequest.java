package org.ieeehongik.backend.domain.file.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ImageUploadUrlRequest(
    @NotBlank String contentType, @NotNull @Positive @Max(5242880) Long size) {}
