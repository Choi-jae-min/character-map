package com.example.charactermap.domain;

import jakarta.persistence.*;

/**
 * 관계도 안에서 쓰는 소속 이름 (가문, 조직, 학교 …).
 * 이름은 관계도 단위로 한 번만 저장하고, 인물 카드는 id로 가리킨다.
 * 그래서 이름을 바꾸면 모든 시점에 같이 바뀐다.
 */
@Entity
public class Affiliation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private RelMap map;

    @Column(nullable = false)
    private String name;

    protected Affiliation() {}

    Affiliation(RelMap map, String name) {
        this.map = map;
        this.name = name;
    }

    public Long getId() { return id; }
    public RelMap getMap() { return map; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
