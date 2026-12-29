package org.ieeehongik.backend.domain.file.exception;

import org.ieeehongik.backend.global.exception.BusinessException;

public class FileException extends BusinessException {
  public FileException(FileErrorCode errorCode) {
    super(errorCode);
  }
}
