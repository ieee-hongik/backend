package org.ieeehongik.backend.global.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.s3")
public record S3Properties(
    @NotBlank String region,
    @NotBlank String bucket,
    @NotBlank String imageBaseUrl,
    @Min(1) @Max(3600) long uploadUrlTtlSeconds) {}
