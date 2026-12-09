package com.example.charactermap.live;

import com.example.charactermap.domain.RelMap;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.repository.MemberRepository;
import com.example.charactermap.security.AccountEnded;
import com.example.charactermap.security.SessionEnds;
import com.example.charactermap.share.AccessChanged;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.CloseStatus;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * 관계도마다 지금 붙어 있는 연결 (메모리에만).
 * 서버 한 대 기준이다. 여러 대로 늘리면 publish를 Postgres LISTEN/NOTIFY로 바꿔 다른 서버에도 전한다 (docs/realtime.md).
 *
 * 연결을 끊는 경우 (정책 5장):
 * - 멤버에서 빠짐·스스로 나감 → 4403
 * - 비공개로 바뀜 → 멤버가 아닌 연결 4403 (지금은 멤버만 붙지만 다시 확인한다)
 * - 관계도 지움 → 4404
 * - 로그아웃·세션 만료·비밀번호 재설정·탈퇴 → 4401
 */
@Component
public class Hub implements HttpSessionListener {
    public static final CloseStatus LOGGED_OUT = new CloseStatus(4401, "logged out");
    public static final CloseStatus NO_ACCESS = new CloseStatus(4403, "no access");
    public static final CloseStatus GONE = new CloseStatus(4404, "map deleted");

    private final Map<Long, Set<Peer>> rooms = new ConcurrentHashMap<>();
    private final MapRepository maps;
    private final MemberRepository members;

    public Hub(MapRepository maps, MemberRepository members, SessionEnds ends) {
        this.maps = maps;
        this.members = members;
        ends.listen((session, login) -> closeIf(p -> p.httpSession().equals(session.getId()), LOGGED_OUT));
    }

    public void join(Peer p) {
        rooms.computeIfAbsent(p.mapId(), k -> ConcurrentHashMap.newKeySet()).add(p);
        presence(p.mapId());
    }

    public void leave(Peer p) {
        Set<Peer> room = rooms.get(p.mapId());
        if (room == null) return;
        room.remove(p);
        if (room.isEmpty()) rooms.remove(p.mapId(), room);
        presence(p.mapId());
    }

    /** 저장이 끝난 연산을 그 관계도의 모든 연결에 (보낸 사람도 받아 seq를 맞춘다). */
    public void publish(long mapId, String json) {
        for (Peer p : peers(mapId)) p.send(json);
    }

    /** 저장하지 않는 값(드래그 중 위치)을 보낸 사람 빼고 전한다. */
    public void relay(Peer from, String json) {
        for (Peer p : peers(from.mapId())) {
            if (p != from) p.send(json);
        }
    }

    public int count() {
        return rooms.values().stream().mapToInt(Set::size).sum();
    }

    /** 지금 이 관계도를 보고 있는 사람 (이름 순, 겹치지 않게). */
    private void presence(long mapId) {
        List<String> names = peers(mapId).stream().map(Peer::username).distinct().sorted().toList();
        String list = names.stream().map(n -> "\"" + n + "\"").collect(Collectors.joining(","));
        publish(mapId, "{\"t\":\"who\",\"users\":[" + list + "]}");
    }

    private Set<Peer> peers(long mapId) {
        return rooms.getOrDefault(mapId, Set.of());
    }

    private void closeIf(Predicate<Peer> hit, CloseStatus status) {
        for (Set<Peer> room : rooms.values()) {
            for (Peer p : room) {
                if (hit.test(p)) p.close(status);
            }
        }
    }

    // ---- 끊기 (DB 저장이 끝난 뒤) ----

    @TransactionalEventListener(fallbackExecution = true)
    public void on(AccessChanged e) {
        if (e.deleted()) {
            peers(e.mapId()).forEach(p -> p.close(GONE));
        } else if (e.accountId() != null) {
            peers(e.mapId()).stream().filter(p -> p.accountId() == e.accountId()).forEach(p -> p.close(NO_ACCESS));
        } else {
            RelMap m = maps.findById(e.mapId()).orElse(null);
            for (Peer p : peers(e.mapId())) {
                if (m == null || !member(m, p.accountId())) p.close(NO_ACCESS);
            }
        }
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void on(AccountEnded e) {
        closeIf(p -> p.accountId() == e.accountId(), LOGGED_OUT);
    }

    /** 세션 만료 (7일)나 invalidate. */
    @Override
    public void sessionDestroyed(HttpSessionEvent se) {
        String id = se.getSession().getId();
        closeIf(p -> p.httpSession().equals(id), LOGGED_OUT);
    }

    private boolean member(RelMap m, long accountId) {
        return m.getOwner().getId() == accountId || members.existsByMapIdAndAccountId(m.getId(), accountId);
    }
}
