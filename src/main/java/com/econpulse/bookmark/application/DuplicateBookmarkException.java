package com.econpulse.bookmark.application;

import com.econpulse.global.error.BusinessException;
import com.econpulse.global.error.ErrorCode;

public class DuplicateBookmarkException extends BusinessException {

    public DuplicateBookmarkException() {
        super(ErrorCode.DUPLICATE_BOOKMARK);
    }
}
