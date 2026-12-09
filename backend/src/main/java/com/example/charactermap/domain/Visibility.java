package com.example.charactermap.domain;

/** 관계도 공개 범위 (정책 5장). 링크 공개는 없다. */
public enum Visibility {
    /** 멤버(작성자·공동작업자)만 본다. 처음 만들면 이것. */
    PRIVATE,
    /** 작품 페이지에 올라가고 비회원도 읽기만 할 수 있다. */
    PUBLIC
}
