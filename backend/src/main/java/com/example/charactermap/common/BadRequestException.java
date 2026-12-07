package com.example.charactermap.common;

/** 요청 내용이 규칙에 맞지 않을 때. 응답은 400. */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
