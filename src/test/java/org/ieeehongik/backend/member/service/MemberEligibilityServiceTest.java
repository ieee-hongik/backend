package org.ieeehongik.backend.member.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;
import org.ieeehongik.backend.global.exception.BusinessException;
import org.ieeehongik.backend.member.domain.MembershipStatus;
import org.ieeehongik.backend.member.domain.Semester;
import org.ieeehongik.backend.member.domain.SemesterConfig;
import org.ieeehongik.backend.member.exception.MemberErrorCode;
import org.ieeehongik.backend.member.repository.SemesterConfigRepository;
import org.ieeehongik.backend.member.repository.SemesterMembershipRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MemberEligibilityServiceTest {

  @Mock private SemesterConfigRepository semesterConfigRepository;

  @Mock private SemesterMembershipRepository semesterMembershipRepository;

  @InjectMocks private MemberEligibilityService memberEligibilityService;

  private static final Long ACCOUNT_ID = 10L;
  private static final Long CURRENT_SEMESTER_ID = 3L;

  @Test
  @DisplayName("M-01: 현재 학기에 승인된 학회원은 검사를 통과한다")
  void approvedMemberPasses() {
    // given
    mockCurrentSemester(CURRENT_SEMESTER_ID);

    when(semesterMembershipRepository.existsByAccount_IdAndSemester_IdAndStatus(
            ACCOUNT_ID, CURRENT_SEMESTER_ID, MembershipStatus.APPROVED))
        .thenReturn(true);

    // when & then
    assertDoesNotThrow(() -> memberEligibilityService.requireCurrentSemesterMember(ACCOUNT_ID));

    verify(semesterMembershipRepository)
        .existsByAccount_IdAndSemester_IdAndStatus(
            ACCOUNT_ID, CURRENT_SEMESTER_ID, MembershipStatus.APPROVED);
  }

  @Test
  @DisplayName("M-02: 현재 학기에 승인되지 않은 계정은 예외가 발생한다")
  void unapprovedMemberThrowsException() {
    // given
    mockCurrentSemester(CURRENT_SEMESTER_ID);

    when(semesterMembershipRepository.existsByAccount_IdAndSemester_IdAndStatus(
            ACCOUNT_ID, CURRENT_SEMESTER_ID, MembershipStatus.APPROVED))
        .thenReturn(false);

    // when
    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> memberEligibilityService.requireCurrentSemesterMember(ACCOUNT_ID));

    // then
    assertEquals(MemberErrorCode.MEMBERSHIP_REQUIRED, exception.getErrorCode());
  }

  @Test
  @DisplayName("M-03: 현재 학기 설정이 없으면 예외가 발생한다")
  void missingSemesterConfigThrowsException() {
    // given
    when(semesterConfigRepository.findById(1L)).thenReturn(Optional.empty());

    // when
    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> memberEligibilityService.requireCurrentSemesterMember(ACCOUNT_ID));

    // then
    assertEquals(MemberErrorCode.CURRENT_SEMESTER_NOT_CONFIGURED, exception.getErrorCode());

    verifyNoInteractions(semesterMembershipRepository);
  }

  @Test
  @DisplayName("M-04: 학회원 조회에는 현재 학기 설정의 semester ID를 사용한다")
  void usesCurrentSemesterId() {
    // given
    Long newSemesterId = 7L;

    mockCurrentSemester(newSemesterId);

    when(semesterMembershipRepository.existsByAccount_IdAndSemester_IdAndStatus(
            ACCOUNT_ID, newSemesterId, MembershipStatus.APPROVED))
        .thenReturn(true);

    // when
    assertDoesNotThrow(() -> memberEligibilityService.requireCurrentSemesterMember(ACCOUNT_ID));

    // then
    verify(semesterMembershipRepository)
        .existsByAccount_IdAndSemester_IdAndStatus(
            ACCOUNT_ID, newSemesterId, MembershipStatus.APPROVED);
  }

  /** DB 없이 현재 운영 학기 조회 결과를 가정한다. */
  private void mockCurrentSemester(Long semesterId) {
    SemesterConfig config = mock(SemesterConfig.class);
    Semester semester = mock(Semester.class);

    when(semesterConfigRepository.findById(1L)).thenReturn(Optional.of(config));

    when(config.getCurrentSemester()).thenReturn(semester);

    when(semester.getId()).thenReturn(semesterId);
  }
}
