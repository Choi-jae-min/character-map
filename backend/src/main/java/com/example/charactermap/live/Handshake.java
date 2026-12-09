package com.example.charactermap.live;

import com.example.charactermap.common.ApiError;
import com.example.charactermap.common.NotFoundException;
import com.example.charactermap.security.CurrentUser;
import com.example.charactermap.security.Login;
import com.example.charactermap.service.AccessGuard;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

/**
 * 연결 전에 확인한다 (Origin은 LiveConfig의 허용 목록이 먼저 본다).
 * 로그인한 세션이 있고 그 관계도의 작성자·공동작업자여야 한다. 아니면 401·403·404로 거절.
 * 필터(SessionCheck)를 거친 뒤라 비밀번호를 바꿨거나 탈퇴한 세션은 이미 비회원이다.
 */
@Component
public class Handshake implements HandshakeInterceptor {
    static final String MAP = "mapId";
    static final String ACCOUNT = "accountId";
    static final String USER = "username";
    static final String SESSION = "httpSession";

    private final AccessGuard guard;

    public Handshake(AccessGuard guard) {
        this.guard = guard;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
                                   Map<String, Object> attributes) {
        if (!(request instanceof ServletServerHttpRequest req)) return false;
        HttpSession session = req.getServletRequest().getSession(false);
        Login login = CurrentUser.get().orElse(null);
        if (session == null || login == null) return deny(response, HttpStatus.UNAUTHORIZED);
        Long mapId = mapId(request.getURI().getPath());
        if (mapId == null) return deny(response, HttpStatus.NOT_FOUND);
        try {
            guard.edit(mapId);
        } catch (NotFoundException e) {
            return deny(response, HttpStatus.NOT_FOUND);
        } catch (ApiError e) {
            return deny(response, HttpStatus.FORBIDDEN);
        }
        attributes.put(MAP, mapId);
        attributes.put(ACCOUNT, login.id());
        attributes.put(USER, login.username());
        attributes.put(SESSION, session.getId());
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
                               Exception exception) {
    }

    private static boolean deny(ServerHttpResponse response, HttpStatus status) {
        response.setStatusCode(status);
        return false;
    }

    /** /ws/maps/12 → 12 */
    static Long mapId(String path) {
        String last = path.substring(path.lastIndexOf('/') + 1);
        try {
            return Long.valueOf(last);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
