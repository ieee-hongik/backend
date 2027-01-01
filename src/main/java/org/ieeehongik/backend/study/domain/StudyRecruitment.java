package org.ieeehongik.backend.study.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Objects;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(
    name = "study_recruitment",
    indexes = @Index(name = "idx_study_recruitment_public", columnList = "status,published_at,id"))
public class StudyRecruitment {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 200)
  private String title;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String description;

  @Column(name = "application_starts_at", nullable = false)
  private Instant applicationStartsAt;

  @Column(name = "application_ends_at", nullable = false)
  private Instant applicationEndsAt;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private StudyRecruitmentStatus status;

  @Column(name = "published_at")
  private Instant publishedAt;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Version private Long version;

  protected StudyRecruitment() {}

  public StudyRecruitment(String title, String description, Instant startsAt, Instant endsAt) {
    if (title == null || title.isBlank() || title.strip().length() > 200) {
      throw new IllegalArgumentException("모집 제목은 1~200자여야 합니다.");
    }
    this.title = title.strip();
    this.description = Objects.requireNonNull(description);
    this.applicationStartsAt = Objects.requireNonNull(startsAt);
    this.applicationEndsAt = Objects.requireNonNull(endsAt);
    if (!startsAt.isBefore(endsAt)) {
      throw new IllegalArgumentException("신청 종료 시각은 시작 시각보다 늦어야 합니다.");
    }
    this.status = StudyRecruitmentStatus.DRAFT;
  }

  // No public write endpoint is provided in this first increment.
  public void publish(Instant publishedAt) {
    if (status != StudyRecruitmentStatus.DRAFT) {
      throw new IllegalStateException("초안 모집만 공개할 수 있습니다.");
    }
    this.publishedAt = Objects.requireNonNull(publishedAt);
    this.status = StudyRecruitmentStatus.PUBLISHED;
  }

  public void cancel() {
    this.status = StudyRecruitmentStatus.CANCELLED;
  }

  public Long getId() {
    return id;
  }

  public String getTitle() {
    return title;
  }

  public String getDescription() {
    return description;
  }

  public Instant getApplicationStartsAt() {
    return applicationStartsAt;
  }

  public Instant getApplicationEndsAt() {
    return applicationEndsAt;
  }

  public Instant getPublishedAt() {
    return publishedAt;
  }

  public StudyRecruitmentStatus getStatus() {
    return status;
  }
}
