package org.ieeehongik.backend.study.repository;

import java.time.Instant;
import java.util.Optional;
import org.ieeehongik.backend.study.domain.StudyRecruitment;
import org.ieeehongik.backend.study.domain.StudyRecruitmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyRecruitmentRepository extends JpaRepository<StudyRecruitment, Long> {
  Page<StudyRecruitment> findByStatusAndPublishedAtLessThanEqual(
      StudyRecruitmentStatus status, Instant now, Pageable pageable);

  Optional<StudyRecruitment> findByIdAndStatusAndPublishedAtLessThanEqual(
      Long id, StudyRecruitmentStatus status, Instant now);
}
