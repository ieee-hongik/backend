package org.ieeehongik.backend.member.service;

import lombok.RequiredArgsConstructor;
import org.ieeehongik.backend.global.exception.BusinessException;
import org.ieeehongik.backend.member.domain.MembershipStatus;
import org.ieeehongik.backend.member.domain.Semester;
import org.ieeehongik.backend.member.exception.MemberErrorCode;
import org.ieeehongik.backend.member.repository.SemesterConfigRepository;
import org.ieeehongik.backend.member.repository.SemesterMembershipRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberEligibilityService {

  private final SemesterConfigRepository semesterConfigRepository;
  private final SemesterMembershipRepository semesterMembershipRepository;

  public void requireCurrentSemesterMember(Long accountId) {

    Semester currentSemester =
        semesterConfigRepository
            .findById(1L)
            .orElseThrow(
                () -> new BusinessException(MemberErrorCode.CURRENT_SEMESTER_NOT_CONFIGURED))
            .getCurrentSemester();

    boolean isApproved =
        semesterMembershipRepository.existsByAccount_IdAndSemester_IdAndStatus(
            accountId, currentSemester.getId(), MembershipStatus.APPROVED);

    if (!isApproved) {
      throw new BusinessException(MemberErrorCode.MEMBERSHIP_REQUIRED);
    }
  }
}
