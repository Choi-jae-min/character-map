package com.example.charactermap.live;

import com.example.charactermap.service.OpService;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.adapter.NativeWebSocketSession;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * /ws/maps/{id} 실시간 연결. 저장은 하지 않는다 (저장은 POST /api/maps/{id}/ops).
 * 받는 것:
 * - {"t":"hello","after":seq} → 놓친 연산을 차례로 ({"t":"replay"}). 너무 많으면 reload=true.
 * - {"t":"drag","snapshotId","id","x","y"} → 다른 멤버에게 바로 전한다. 1초에 20번까지만.
 * - {"t":"ping"} → {"t":"pong"}
 * 보내는 것: ready, replay, op, drag, who, pong.
 */
@Component
public class LiveSocket extends TextWebSocketHandler {
    static final String PEER = "peer";

    private final Hub hub;
    private final OpService ops;
    private final JsonMapper json;

    public LiveSocket(Hub hub, OpService ops, JsonMapper json) {
        this.hub = hub;
        this.ops = ops;
        this.json = json;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        // 받는 메시지는 작다 (드래그 위치). 90초 동안 아무것도 없으면 끊는다 (화면은 20초마다 ping).
        session.setTextMessageSizeLimit(4096);
        session.setBinaryMessageSizeLimit(1024);
        if (session instanceof NativeWebSocketSession n && n.getNativeSession() instanceof jakarta.websocket.Session js) {
            js.setMaxIdleTimeout(90_000);
        }
        Map<String, Object> a = session.getAttributes();
        Peer p = new Peer(session, (Long) a.get(Handshake.MAP), (Long) a.get(Handshake.ACCOUNT),
                (String) a.get(Handshake.USER), (String) a.get(Handshake.SESSION));
        a.put(PEER, p);
        p.send("{\"t\":\"ready\",\"me\":\"" + p.username() + "\"}");
        hub.join(p);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        Peer p = (Peer) session.getAttributes().get(PEER);
        if (p == null) return;
        JsonNode m;
        try {
            m = json.readTree(message.getPayload());
        } catch (RuntimeException e) {
            return;
        }
        switch (m.path("t").asString("")) {
            case "hello" -> replay(p, m.path("after").asLong(0));
            case "drag" -> drag(p, m);
            case "ping" -> p.send("{\"t\":\"pong\"}");
            default -> { }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Peer p = (Peer) session.getAttributes().get(PEER);
        if (p != null) hub.leave(p);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable e) {
        Peer p = (Peer) session.getAttributes().get(PEER);
        if (p != null) p.close(CloseStatus.SERVER_ERROR);
    }

    /** 이미 방에 들어간 뒤에 읽으므로 그 사이 연산도 빠지지 않는다 (겹치면 화면이 seq로 거른다). */
    private void replay(Peer p, long after) {
        p.send(ops.since(p.mapId(), Math.max(0, after)).json());
    }

    private void drag(Peer p, JsonNode m) {
        double x = m.path("x").asDouble(Double.NaN), y = m.path("y").asDouble(Double.NaN);
        long snapshotId = m.path("snapshotId").asLong(0), id = m.path("id").asLong(0);
        if (!Double.isFinite(x) || !Double.isFinite(y) || snapshotId <= 0 || id <= 0) return;
        if (!p.dragAllowed(System.currentTimeMillis())) return;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("t", "drag");
        out.put("by", p.username());
        out.put("snapshotId", snapshotId);
        out.put("id", id);
        out.put("x", Math.round(x * 10) / 10.0);
        out.put("y", Math.round(y * 10) / 10.0);
        hub.relay(p, json.writeValueAsString(out));
    }
}
