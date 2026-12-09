package com.example.charactermap.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 관계도 변경 연산 하나 (정책 5·7장). seq는 관계도 version과 같고 1씩 오른다.
 * body는 멤버에게 보낸 알림 그대로(JSON). 다시 연결한 화면에 빠진 것을 다시 보낼 때 쓴다.
 * target은 고친 줄 ("relation:12"). 같은 줄이 겹칠 때 누가 마지막으로 고쳤는지 찾는다.
 */
@Entity
@Table(name = "map_op")
public class MapOp {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long mapId;

    @Column(nullable = false)
    private long seq;

    private Long accountId;

    @Column(length = 64)
    private String clientOpId;

    @Column(nullable = false, length = 30)
    private String kind;

    @Column(length = 40)
    private String target;

    @Column(nullable = false, length = 8000)
    private String body;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected MapOp() {}

    public MapOp(Long mapId, long seq, Long accountId, String clientOpId, String kind, String target, String body) {
        this.mapId = mapId;
        this.seq = seq;
        this.accountId = accountId;
        this.clientOpId = clientOpId;
        this.kind = kind;
        this.target = target;
        this.body = body;
    }

    public Long getId() { return id; }
    public Long getMapId() { return mapId; }
    public long getSeq() { return seq; }
    public Long getAccountId() { return accountId; }
    public String getClientOpId() { return clientOpId; }
    public String getKind() { return kind; }
    public String getTarget() { return target; }
    public String getBody() { return body; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
