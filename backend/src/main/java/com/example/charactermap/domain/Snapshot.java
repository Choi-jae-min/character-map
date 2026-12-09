package com.example.charactermap.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 관계도의 한 시점 (예: "시즌 1 끝", "100화 기준").
 * 관계는 한 줄씩(RelationLine), 인물 카드는 CharacterCard로 저장한다.
 * relationsText는 예전 저장 방식이라, 화면이 처음 열 때 한 줄씩으로 옮기고 비운다.
 */
@Entity
public class Snapshot {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 고친 번호. 고칠 때마다 1씩 오른다 (같은 줄 겹침 확인, 정책 5장). */
    @Column(nullable = false)
    private long rev = 1;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private RelMap map;

    @Column(nullable = false)
    private String name;

    /** 몇 화까지의 내용인지 (선택, 숫자). 작품 페이지 회차 순 정렬과 스포일러 확인 창에 쓴다 (정책 8장). */
    private Integer episode;

    private int sortOrder;

    // H2에선 긴 문자열, Postgres에선 text로 만들어진다.
    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    private String relationsText = "";

    /** 마지막으로 고친 때. 홈 화면 "내 관계도"를 최근에 고친 순서로 보여 줄 때 쓴다. 예전 행은 비어 있다. */
    private LocalDateTime updatedAt = LocalDateTime.now();

    @OneToMany(mappedBy = "snapshot", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CharacterCard> cards = new ArrayList<>();

    @OneToMany(mappedBy = "snapshot", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<RelationLine> relations = new ArrayList<>();

    protected Snapshot() {}

    Snapshot(RelMap map, String name, int sortOrder, String relationsText) {
        this.map = map;
        this.name = name;
        this.sortOrder = sortOrder;
        this.relationsText = relationsText == null ? "" : relationsText;
    }

    /** 앞 시점의 관계, 색, 별표, 인물 카드(위치·소속·주요 인물 표시)를 그대로 복사한다. */
    void copyFrom(Snapshot o) {
        relationsText = o.relationsText;
        for (CharacterCard c : o.cards) card(c.getName()).copyFrom(c);
        for (RelationLine r : o.relations) addRelation().copyFrom(r);
    }

    public CharacterCard card(String characterName) {
        return findCard(characterName).orElseGet(() -> {
            CharacterCard c = new CharacterCard(this, characterName);
            cards.add(c);
            return c;
        });
    }

    public java.util.Optional<CharacterCard> findCard(String characterName) {
        return cards.stream().filter(c -> c.getName().equals(characterName)).findFirst();
    }

    public RelationLine addRelation() {
        RelationLine r = new RelationLine(this, relations.size());
        relations.add(r);
        return r;
    }

    public void clearRelations() { relations.clear(); }

    /** 관계·카드·이름을 고칠 때 부른다. 관계도의 고친 때도 함께 바꾼다. */
    public void touch() {
        updatedAt = LocalDateTime.now();
        map.touch();
    }

    /** 관계도에 나오는 인물 수 (카드가 있거나 관계에 나온 이름). */
    public int peopleCount() {
        java.util.Set<String> names = new java.util.HashSet<>();
        for (CharacterCard c : cards) names.add(c.getName());
        for (RelationLine r : relations) { names.add(r.getFromName()); names.add(r.getToName()); }
        return names.size();
    }

    public Long getId() { return id; }
    public long getRev() { return rev; }
    public void bump() { rev++; }
    public RelMap getMap() { return map; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getEpisode() { return episode; }
    public void setEpisode(Integer episode) { this.episode = episode; }
    public int getSortOrder() { return sortOrder; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public String getRelationsText() { return relationsText; }
    public void setRelationsText(String relationsText) { this.relationsText = relationsText; }
    public List<CharacterCard> getCards() { return cards; }
    public List<RelationLine> getRelations() { return relations; }
}
