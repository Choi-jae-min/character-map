package com.example.charactermap.domain;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 작품의 한 시점 (예: "시즌 1 끝", "100화 기준").
 * 관계는 사용자가 적은 텍스트(relationsText) 그대로 저장하고, 화면에서 해석해서 그린다.
 * 인물 카드(위치, 설명, 뱃지)는 CharacterCard로 따로 저장한다.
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

    @Lob
    @Column(columnDefinition = "CLOB")
    private String relationsText = "";

    @OneToMany(mappedBy = "snapshot", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CharacterCard> cards = new ArrayList<>();

    protected Snapshot() {}

    Snapshot(Work work, String name, int sortOrder, String relationsText) {
        this.work = work;
        this.name = name;
        this.sortOrder = sortOrder;
        this.relationsText = relationsText == null ? "" : relationsText;
    }

    public CharacterCard card(String characterName) {
        return cards.stream().filter(c -> c.getName().equals(characterName)).findFirst().orElseGet(() -> {
            CharacterCard c = new CharacterCard(this, characterName);
            cards.add(c);
            return c;
        });
    }

    public Long getId() { return id; }
    public Work getWork() { return work; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getSortOrder() { return sortOrder; }
    public String getRelationsText() { return relationsText; }
    public void setRelationsText(String relationsText) { this.relationsText = relationsText; }
    public List<CharacterCard> getCards() { return cards; }
}
