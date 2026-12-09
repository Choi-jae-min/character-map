package com.example.charactermap.security;

import jakarta.servlet.http.HttpSession;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;

/**
 * 로그인 세션이 끝날 때(로그아웃, 비밀번호 재설정, 탈퇴로 끊김) 알릴 곳 목록.
 * 실시간 편집(5단계)이 여기에 붙어서 그 세션의 연결을 끊는다.
 */
public class SessionEnds {
    private final List<BiConsumer<HttpSession, Login>> listeners = new CopyOnWriteArrayList<>();

    public void listen(BiConsumer<HttpSession, Login> l) {
        listeners.add(l);
    }

    public void ended(HttpSession session, Login login) {
        for (var l : listeners) l.accept(session, login);
    }
}
