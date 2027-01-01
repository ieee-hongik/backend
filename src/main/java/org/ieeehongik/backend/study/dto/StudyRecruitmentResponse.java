package org.ieeehongik.backend.study.dto;

import java.time.Instant;
import java.util.List;
import org.ieeehongik.backend.study.domain.StudyRecruitment;

public final class StudyRecruitmentResponse {
  private StudyRecruitmentResponse() {}

  public enum ApplicationStatus {
    UPCOMING,
    OPEN,
    CLOSED
  }

  public record Summary(
      Long id,
      String title,
      Instant applicationStartsAt,
      Instant applicationEndsAt,
      Instant publishedAt,
      ApplicationStatus applicationStatus) {}

  public record Detail(
      Long id,
      String title,
      String description,
      Instant applicationStartsAt,
      Instant applicationEndsAt,
      Instant publishedAt,
      ApplicationStatus applicationStatus) {}

  public record Page(List<Summary> items, int page, int size, long totalElements, int totalPages) {}

  public static Summary summary(StudyRecruitment recruitment, Instant now) {
    return new Summary(
        recruitment.getId(),
        recruitment.getTitle(),
        recruitment.getApplicationStartsAt(),
        recruitment.getApplicationEndsAt(),
        recruitment.getPublishedAt(),
        status(recruitment, now));
  }

  public static Detail detail(StudyRecruitment recruitment, Instant now) {
    return new Detail(
        recruitment.getId(),
        recruitment.getTitle(),
        recruitment.getDescription(),
        recruitment.getApplicationStartsAt(),
        recruitment.getApplicationEndsAt(),
        recruitment.getPublishedAt(),
        status(recruitment, now));
  }

  private static ApplicationStatus status(StudyRecruitment recruitment, Instant now) {
    if (now.isBefore(recruitment.getApplicationStartsAt())) return ApplicationStatus.UPCOMING;
    return now.isBefore(recruitment.getApplicationEndsAt())
        ? ApplicationStatus.OPEN
        : ApplicationStatus.CLOSED;
  }
}
