package com.example.charactermap.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** 관계도의 공동작업자 한 명. 작성자는 RelMap.owner라서 여기 없다. */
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
    private LocalDateTime joinedAt = LocalDateTime.now();

    protected MapMember() {}

    public MapMember(RelMap map, Account account) {
        this.map = map;
        this.account = account;
    }

    public Long getId() { return id; }
    public RelMap getMap() { return map; }
    public Account getAccount() { return account; }
    public LocalDateTime getJoinedAt() { return joinedAt; }
}
