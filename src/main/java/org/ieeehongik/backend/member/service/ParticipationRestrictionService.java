package org.ieeehongik.backend.member.service;

import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.ieeehongik.backend.global.exception.BusinessException;
import org.ieeehongik.backend.member.domain.ParticipationScope;
import org.ieeehongik.backend.member.exception.MemberErrorCode;
import org.ieeehongik.backend.member.repository.ParticipationRestrictionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ParticipationRestrictionService {

  private final ParticipationRestrictionRepository participationRestrictionRepository;

  public void requireParticipationAllowed(Long accountId, ParticipationScope scope) {
    boolean isRestricted =
        participationRestrictionRepository.existsActiveRestriction(
            accountId, scope, LocalDateTime.now());

    if (isRestricted) {
      throw new BusinessException(MemberErrorCode.PARTICIPATION_RESTRICTED);
    }
  }
}
