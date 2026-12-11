package com.example.charactermap.web;

import com.example.charactermap.common.ApiError;
import com.example.charactermap.common.BadRequestException;
import com.example.charactermap.common.NotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Locale;

/** 서비스에서 던진 예외를 화면이 읽을 수 있는 오류 응답(detail에 한국어 안내, code)으로 바꾼다. */
@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(NotFoundException.class)
    public ProblemDetail notFound(NotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "NOT_FOUND", e.getMessage());
    }

    @ExceptionHandler(BadRequestException.class)
    public ProblemDetail badRequest(BadRequestException e) {
        return problem(HttpStatus.BAD_REQUEST, "BAD_REQUEST", e.getMessage());
    }

    @ExceptionHandler(ApiError.class)
    public ResponseEntity<ProblemDetail> api(ApiError e) {
        var res = ResponseEntity.status(e.getStatus());
        if (e.getStatus() == HttpStatus.TOO_MANY_REQUESTS) res.header("Retry-After", "60");
        ProblemDetail p = problem(e.getStatus(), e.getCode(), e.getMessage());
        e.getExtra().forEach(p::setProperty);
        return res.body(p);
    }

    /**
     * DB 제약 위반. 동시 가입으로 아이디·이메일 유일 제약에 걸리면 가입 확인 때와 같은 409로,
     * 그 밖은 내부를 드러내지 않는 일반 409로.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> integrity(DataIntegrityViolationException e) {
        String m = String.valueOf(e.getMostSpecificCause().getMessage()).toLowerCase(Locale.ROOT);
        if (m.contains("uk_account_username")) return api(ApiError.usernameTaken());
        if (m.contains("uk_account_email")) return api(ApiError.emailTaken());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(problem(HttpStatus.CONFLICT, "CONFLICT", "다른 데이터와 겹쳐서 저장하지 못했어요. 다시 시도해 주세요."));
    }

    /**
     * 본문을 읽지 못함. 읽다가 크기 상한(BodyLimit)을 넘은 것이면 413 (chunked처럼 Content-Length가 없던 요청),
     * 그 밖(깨진 JSON 등)은 400.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> unreadable(HttpMessageNotReadableException e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof BodyLimit.TooLarge) {
                return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).header("Connection", "close")
                        .body(problem(HttpStatus.CONTENT_TOO_LARGE, "TOO_LARGE", t.getMessage()));
            }
        }
        return ResponseEntity.badRequest().body(problem(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "요청 내용을 읽을 수 없어요."));
    }

    static ProblemDetail problem(HttpStatus status, String code, String message) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(status, message);
        p.setProperty("code", code);
        return p;
    }
}
