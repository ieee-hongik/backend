package org.ieeehongik.backend.study.service;

import java.time.Clock;
import java.time.Instant;
import org.ieeehongik.backend.global.exception.BusinessException;
import org.ieeehongik.backend.study.domain.StudyRecruitmentStatus;
import org.ieeehongik.backend.study.dto.StudyRecruitmentResponse;
import org.ieeehongik.backend.study.exception.StudyErrorCode;
import org.ieeehongik.backend.study.repository.StudyRecruitmentRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StudyRecruitmentQueryService {
  private final StudyRecruitmentRepository repository;
  private final Clock clock;

  public StudyRecruitmentQueryService(
      StudyRecruitmentRepository repository, @Qualifier("studyClock") Clock clock) {
    this.repository = repository;
    this.clock = clock;
  }

  public StudyRecruitmentResponse.Page list(int page, int size) {
    if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE)
      throw new BusinessException(StudyErrorCode.INVALID_STUDY_QUERY);
    Instant now = clock.instant();
    var result =
        repository.findByStatusAndPublishedAtLessThanEqual(
            StudyRecruitmentStatus.PUBLISHED,
            now,
            PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "publishedAt", "id")));
    return new StudyRecruitmentResponse.Page(
        result.getContent().stream()
            .map(item -> StudyRecruitmentResponse.summary(item, now))
            .toList(),
        page,
        size,
        result.getTotalElements(),
        result.getTotalPages());
  }

  public StudyRecruitmentResponse.Detail detail(long id) {
    if (id < 1) throw new BusinessException(StudyErrorCode.INVALID_STUDY_QUERY);
    Instant now = clock.instant();
    var item =
        repository
            .findByIdAndStatusAndPublishedAtLessThanEqual(id, StudyRecruitmentStatus.PUBLISHED, now)
            .orElseThrow(() -> new BusinessException(StudyErrorCode.STUDY_RECRUITMENT_NOT_FOUND));
    return StudyRecruitmentResponse.detail(item, now);
  }
}
