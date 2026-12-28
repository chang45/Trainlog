package org.examplexxx.trainlog.result;

import lombok.Data;
import org.examplexxx.trainlog.enums.ErrorCode;


/**
 * 统一返回结果，code 为 0 表示成功。
 */
@Data
public class Result<T> {

    private final int code;
    private final String message;
    private final T data;

    private Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> Result<T> success(T data) {
        return new Result<>(0, "ok", data);
    }

    public static <T> Result<T> success(String message, T data) {
        return new Result<>(0, message, data);
    }

    public static <T> Result<T> error(int code, String message) {
        return new Result<>(code, message, null);
    }

    public static <T> Result<T> error(ErrorCode errorCode) {
        return new Result<>(errorCode.getCode(), errorCode.getMessage(), null);
    }

    public static <T> Result<T> error(ErrorCode errorCode, Object... args) {
        return new Result<>(errorCode.getCode(),
                java.text.MessageFormat.format(errorCode.getMessage(), args), null);
    }

}
