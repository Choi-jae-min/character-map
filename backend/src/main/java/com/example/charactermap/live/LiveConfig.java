package com.example.charactermap.live;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import java.net.URI;

/**
 * 실시간 편집 연결 /ws/maps/{id}.
 * Origin: 같은 주소이거나 화면 주소(app.base-url)만. 다른 사이트가 사용자 쿠키로 붙는 것을 막는다.
 */
@Configuration
@EnableWebSocket
public class LiveConfig implements WebSocketConfigurer {
    private final LiveSocket socket;
    private final Handshake handshake;
    private final String origin;

    public LiveConfig(LiveSocket socket, Handshake handshake, @Value("${app.base-url}") String baseUrl) {
        this.socket = socket;
        this.handshake = handshake;
        URI u = URI.create(baseUrl);
        this.origin = u.getScheme() + "://" + u.getAuthority();
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(socket, "/ws/maps/*")
                .addInterceptors(handshake)
                .setAllowedOrigins(origin);
    }
}
