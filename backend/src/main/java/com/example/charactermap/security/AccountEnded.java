package com.example.charactermap.security;

/**
 * 이 계정의 모든 세션이 끝남: 비밀번호 재설정, 탈퇴.
 * 다른 기기의 세션은 다음 요청 때 SessionCheck가 끊고, 실시간 연결은 DB 저장이 끝난 뒤 바로 끊는다.
 */
public record AccountEnded(long accountId) {}
