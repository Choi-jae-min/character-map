package com.example.charactermap.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 관계도의 공동작업자 한 명. 작성자는 RelMap.owner라서 여기 없다.
 * seat: 자리 번호 1~2. (map_id, seat)가 유일해서 동시에 수락해도 3명을 넘지 않는다 (정책 5장).
 */
@Entity
@Table(name = "map_member", uniqueConstraints = @UniqueConstraint(columnNames = {"map_id", "account_id"}))
public class MapMember {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private RelMap map;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Account account;

    @Column(nullable = false)
    private short seat;

    @Column(nullable = false)
    private LocalDateTime joinedAt = LocalDateTime.now();

    protected MapMember() {}

    public MapMember(RelMap map, Account account, int seat) {
        this.map = map;
        this.account = account;
        this.seat = (short) seat;
    }

    public Long getId() { return id; }
    public RelMap getMap() { return map; }
    public Account getAccount() { return account; }
    public int getSeat() { return seat; }
    public LocalDateTime getJoinedAt() { return joinedAt; }
}
