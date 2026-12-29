package org.ieeehongik.backend.domain.file.exception;

import org.ieeehongik.backend.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum FileErrorCode implements ErrorCode {
  INVALID_UPLOAD_REQUEST(HttpStatus.BAD_REQUEST, "이미지 업로드 요청이 올바르지 않습니다."),
  AUTHENTICATION_REQUIRED(HttpStatus.UNAUTHORIZED, "인증이 필요합니다."),
  UPLOAD_FORBIDDEN(HttpStatus.FORBIDDEN, "이미지 업로드 권한이 없습니다."),
  IMAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "업로드한 이미지를 찾을 수 없습니다."),
  UPLOAD_CONFLICT(HttpStatus.CONFLICT, "업로드 상태가 변경되었습니다. 다시 시도해 주세요."),
  INVALID_IMAGE(HttpStatus.UNPROCESSABLE_CONTENT, "이미지의 형식, 용량 또는 해상도를 확인해 주세요."),
  STORAGE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "이미지 저장소를 사용할 수 없습니다. 잠시 후 다시 시도해 주세요.");

  private final HttpStatus status;
  private final String message;

  FileErrorCode(HttpStatus status, String message) {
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
