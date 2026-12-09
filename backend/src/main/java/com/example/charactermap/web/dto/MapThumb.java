package com.example.charactermap.web.dto;

import com.example.charactermap.domain.CharacterCard;
import com.example.charactermap.domain.RelationLine;
import com.example.charactermap.domain.Snapshot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 관계도 썸네일: 이름 없는 모양 (정책 8장 "작품 썸네일", 디자인 "관계도 썸네일").
 * 인물 이름·관계 이름·설명·뱃지·사진은 담지 않는다. 인물은 순번으로만 가리킨다.
 * people: 관계가 많은 순서로 최대 8명. x·y가 비어 있으면 자동 배치 전.
 * lines: a·b는 people의 순번. color는 별표 관계일 때만 (별표가 없는 관계는 회색으로 그린다).
 */
public record MapThumb(List<Person> people, List<Line> lines) {
    public static final int MAX_PEOPLE = 8;

    public record Person(Double x, Double y, boolean main) {}

    /** kind: one · both · none. dashed: 비밀·끝난 관계. */
    public record Line(int a, int b, String kind, String color, boolean dashed) {}

    public static MapThumb of(Snapshot s) {
        // 인물: 카드 순서, 그다음 관계에만 나온 이름
        Map<String, Integer> degree = new LinkedHashMap<>();
        for (CharacterCard c : s.getCards()) degree.put(c.getName(), 0);
        for (RelationLine r : s.getRelations()) {
            degree.merge(r.getFromName(), 1, Integer::sum);
            degree.merge(r.getToName(), 1, Integer::sum);
        }
        // 앱과 같은 자동 주요 인물 규칙 (frontend geometry.ts autoMain)
        int top = Math.max(1, degree.values().stream().mapToInt(Integer::intValue).max().orElse(0));
        double cut = Math.max(3, top * 0.6);

        List<String> picked = degree.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
                .limit(MAX_PEOPLE).map(Map.Entry::getKey).toList();

        Map<String, Integer> index = new HashMap<>();
        List<Person> people = new ArrayList<>();
        for (String name : picked) {
            index.put(name, people.size());
            CharacterCard c = s.findCard(name).orElse(null);
            Boolean override = c == null ? null : c.getMainOverride();
            boolean main = override != null ? override : degree.get(name) >= cut;
            people.add(new Person(c == null ? null : c.getX(), c == null ? null : c.getY(), main));
        }

        List<Line> lines = new ArrayList<>();
        for (RelationLine r : s.getRelations()) {
            Integer a = index.get(r.getFromName()), b = index.get(r.getToName());
            if (a == null || b == null || a.equals(b)) continue;
            lines.add(new Line(a, b, r.getKind(), r.isStarred() ? r.getColor() : null, !"open".equals(r.getStatus())));
        }
        return new MapThumb(people, lines);
    }
}
