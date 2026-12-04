package org.ieeehongik.backend.member.exception;

import org.ieeehongik.backend.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum MemberErrorCode implements ErrorCode {

  // 403 Forbidden
  MEMBERSHIP_REQUIRED(HttpStatus.FORBIDDEN, "현재 학기에 승인된 학회원이 아닙니다."),
  PARTICIPATION_RESTRICTED(HttpStatus.FORBIDDEN, "해당 활동에 참여 제한이 적용 중입니다."),

  // 500 Internal Server Error
  CURRENT_SEMESTER_NOT_CONFIGURED(HttpStatus.INTERNAL_SERVER_ERROR, "현재 학기 설정이 없습니다.");

  private final HttpStatus status;
  private final String message;

  MemberErrorCode(HttpStatus status, String message) {
    this.status = status;
    this.message = message;
  }

  @Override
  public HttpStatus getStatus() {
    return status;
  }

  @Override
  public String getCode() {
    return name();
  }

  @Override
  public String getMessage() {
    return message;
  }
}
