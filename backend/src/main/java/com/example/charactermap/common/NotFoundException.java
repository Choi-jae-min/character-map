package com.example.charactermap.common;

/** 찾는 작품·시점·소속이 없을 때. 응답은 404. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
