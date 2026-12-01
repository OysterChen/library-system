package com.chenshenghao.library.common;

import lombok.Getter;

/**
 * 业务异常：借书没库存、重复借阅这类"预期内"的错误都抛它，
 * 由 GlobalExceptionHandler 统一转成 Result
 */
@Getter
public class BusinessException extends RuntimeException {

    private final Integer code;

    public BusinessException(String message) {
        this(400, message);
    }

    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }
}
