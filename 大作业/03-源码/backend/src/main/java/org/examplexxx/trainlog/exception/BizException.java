package org.examplexxx.trainlog.exception;

import org.examplexxx.trainlog.enums.ErrorCode;

public class BizException extends RuntimeException {

    private final int code;

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    /**
     * 用统一错误码构造，避免消息散落在各处。
     */
    public BizException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.code = errorCode.getCode();
    }

    /**
     * 带参数的错误码，例如 "最多创建 {0} 个计划"。
     */
    public BizException(ErrorCode errorCode, Object... args) {
        super(args == null || args.length == 0
                ? errorCode.getMessage()
                : java.text.MessageFormat.format(errorCode.getMessage(), args));
        this.code = errorCode.getCode();
    }

    public int getCode() {
        return code;
    }
}
