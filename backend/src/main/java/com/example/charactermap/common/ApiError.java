package com.example.charactermap.common;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;

/**
 * 상태 코드와 화면이 구분할 짧은 코드(code)가 있는 오류. 응답은 ProblemDetail(detail에 한국어 안내, code).
 * 예: 401 LOGIN_REQUIRED, 403 FORBIDDEN, 403 EMAIL_UNVERIFIED, 409 TAKEN, 429 TOO_MANY
 */
public class ApiError extends RuntimeException {
    private final HttpStatus status;
    private final String code;
    private final Map<String, Object> extra = new LinkedHashMap<>();

    public ApiError(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static ApiError loginRequired() {
        return new ApiError(HttpStatus.UNAUTHORIZED, "LOGIN_REQUIRED", "로그인이 필요해요.");
    }

    public static ApiError forbidden(String message) {
        return new ApiError(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }

    public static ApiError conflict(String code, String message) {
        return new ApiError(HttpStatus.CONFLICT, code, message);
    }

    public static ApiError usernameTaken() {
        return conflict("USERNAME_TAKEN", "이미 쓰는 아이디예요.");
    }

    public static ApiError emailTaken() {
        return conflict("EMAIL_TAKEN", "이미 가입한 이메일이에요. 비밀번호 찾기를 해 보세요.");
    }

    public static ApiError tooMany() {
        return new ApiError(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY", "요청이 너무 많아요. 잠시 뒤에 다시 해 주세요.");
    }

    /** 응답에 같이 넣을 값 (예: 겹침이면 mine, theirs, by). */
    public ApiError with(String key, Object value) {
        extra.put(key, value);
        return this;
    }

    public Map<String, Object> getExtra() { return extra; }
    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }
}
