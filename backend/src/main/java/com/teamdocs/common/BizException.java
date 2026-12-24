package com.teamdocs.common;

public class BizException extends RuntimeException {

    /** HTTP 状态码，同时作为响应体 code。 */
    private final int status;
    /** 需要随错误一起返回给前端的补充数据，可为空。 */
    private final Object data;

    public BizException(int status, String message) {
        this(status, message, null);
    }

    public BizException(int status, String message, Object data) {
        super(message);
        this.status = status;
        this.data = data;
    }

    public int getStatus() {
        return status;
    }

    public Object getData() {
        return data;
    }

    public static BizException badRequest(String message) {
        return new BizException(400, message);
    }

    public static BizException unauthorized(String message) {
        return new BizException(401, message);
    }

    public static BizException forbidden(String message) {
        return new BizException(403, message);
    }

    public static BizException notFound(String message) {
        return new BizException(404, message);
    }

    public static BizException conflict(String message) {
        return new BizException(409, message);
    }

    public static BizException conflict(String message, Object data) {
        return new BizException(409, message, data);
    }
}