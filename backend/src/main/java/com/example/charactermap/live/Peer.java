package com.example.charactermap.live;

import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.io.IOException;

/** 관계도 하나에 붙은 연결 하나. 보내기는 여러 스레드에서 와도 차례로 나간다. */
public class Peer {
    /** 서버가 받는 드래그 위치 수 (1초에). 화면은 10번 보낸다. */
    static final int DRAG_PER_SECOND = 20;
    // 느린 연결이 다른 사람 알림을 막지 않게: 5초 안에 못 보내거나 256KB가 밀리면 끊는다
    private static final int SEND_MS = 5_000;
    private static final int BUFFER = 256 * 1024;

    private final WebSocketSession socket;
    private final long mapId;
    private final long accountId;
    private final String username;
    private final String httpSession;
    private long window;
    private int drags;

    public Peer(WebSocketSession raw, long mapId, long accountId, String username, String httpSession) {
        this.socket = new ConcurrentWebSocketSessionDecorator(raw, SEND_MS, BUFFER,
                ConcurrentWebSocketSessionDecorator.OverflowStrategy.TERMINATE);
        this.mapId = mapId;
        this.accountId = accountId;
        this.username = username;
        this.httpSession = httpSession;
    }

    public void send(String text) {
        if (!socket.isOpen()) return;
        try {
            socket.sendMessage(new TextMessage(text));
        } catch (IOException | RuntimeException e) {
            close(CloseStatus.SESSION_NOT_RELIABLE);
        }
    }

    public void close(CloseStatus status) {
        try {
            socket.close(status);
        } catch (IOException | RuntimeException ignored) {
            // 이미 끊김
        }
    }

    /** 이번 1초에 드래그를 더 받을 수 있는지. 넘으면 그 위치는 버린다 (저장하지 않는 값이라 괜찮다). */
    synchronized boolean dragAllowed(long nowMs) {
        long w = nowMs / 1000;
        if (w != window) {
            window = w;
            drags = 0;
        }
        return ++drags <= DRAG_PER_SECOND;
    }

    public String id() { return socket.getId(); }
    public long mapId() { return mapId; }
    public long accountId() { return accountId; }
    public String username() { return username; }
    public String httpSession() { return httpSession; }
}
