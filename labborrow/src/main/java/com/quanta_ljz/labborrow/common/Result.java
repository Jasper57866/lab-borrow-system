package com.quanta_ljz.labborrow.common;

import lombok.Data;

@Data
public class Result<T> {

    private String code;
    private String message;
    private T data;
    private String traceId;

    private Result(String code, String message, T data, String traceId) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.traceId = traceId;
    }

    public static <T> Result<T> success(T data) {
        return new Result<>("OK", "success", data, "trace-" + System.currentTimeMillis());
    }

    public static <T> Result<T> error(String code, String message) {
        return new Result<>(code, message, null, "trace-" + System.currentTimeMillis());
    }
}
