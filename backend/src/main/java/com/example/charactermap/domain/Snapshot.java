package com.example.charactermap.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.util.ArrayList;
import java.util.List;

/**
 * 작품의 한 시점 (예: "시즌 1 끝", "100화 기준").
 * 관계는 한 줄씩(RelationLine), 인물 카드는 CharacterCard로 저장한다.
 * relationsText는 예전 저장 방식이라, 화면이 처음 열 때 한 줄씩으로 옮기고 비운다.
 */
@Entity
public class Snapshot {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Work work;

    @Column(nullable = false)
    private String name;

    private int sortOrder;

    // H2에선 긴 문자열, Postgres에선 text로 만들어진다.
    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    private String relationsText = "";

    @OneToMany(mappedBy = "snapshot", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CharacterCard> cards = new ArrayList<>();

    @OneToMany(mappedBy = "snapshot", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<RelationLine> relations = new ArrayList<>();

    protected Snapshot() {}

    Snapshot(Work work, String name, int sortOrder, String relationsText) {
        this.work = work;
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

    public Long getId() { return id; }
    public Work getWork() { return work; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getSortOrder() { return sortOrder; }
    public String getRelationsText() { return relationsText; }
    public void setRelationsText(String relationsText) { this.relationsText = relationsText; }
    public List<CharacterCard> getCards() { return cards; }
    public List<RelationLine> getRelations() { return relations; }
}
