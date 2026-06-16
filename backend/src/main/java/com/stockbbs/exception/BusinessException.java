package com.stockbbs.exception;

/**
 * 统一业务异常，包含错误码和 HTTP 状态码
 */
public class BusinessException extends RuntimeException {

    private final String errorCode;
    private final int httpStatus;

    public BusinessException(String errorCode, String message) {
        this(errorCode, message, 400);
    }

    public BusinessException(String errorCode, String message, int httpStatus) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    // 常用工厂方法
    public static BusinessException badRequest(String message) {
        return new BusinessException("BAD_REQUEST", message, 400);
    }

    public static BusinessException unauthorized(String message) {
        return new BusinessException("AUTH_REQUIRED", message, 401);
    }

    public static BusinessException forbidden(String message) {
        return new BusinessException("FORBIDDEN", message, 403);
    }

    public static BusinessException notFound(String message) {
        return new BusinessException("NOT_FOUND", message, 404);
    }

    public static BusinessException conflict(String message) {
        return new BusinessException("CONFLICT", message, 409);
    }

    public static BusinessException rateLimited(String message) {
        return new BusinessException("RATE_LIMITED", message, 429);
    }

    public static BusinessException internal(String message) {
        return new BusinessException("INTERNAL_ERROR", message, 500);
    }
}
