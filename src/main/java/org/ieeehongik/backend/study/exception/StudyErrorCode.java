package org.ieeehongik.backend.study.exception;

import org.ieeehongik.backend.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum StudyErrorCode implements ErrorCode {
  STUDY_RECRUITMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "모집을 찾을 수 없습니다."),
  INVALID_STUDY_QUERY(HttpStatus.BAD_REQUEST, "조회 조건이 올바르지 않습니다.");
  private final HttpStatus status;
  private final String message;

  StudyErrorCode(HttpStatus status, String message) {
    this.status = status;
    this.message = message;
  }

  public HttpStatus getStatus() {
    return status;
  }

  public String getCode() {
    return name();
  }

  public String getMessage() {
    return message;
  }
}
