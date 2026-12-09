package com.example.charactermap.web.dto;

import java.util.List;
import java.util.Map;

/**
 * 한 시점의 관계와 인물 카드. rev는 시점 이름·회차를 고칠 때 쓴다.
 * labelColors: 같은 관계도의 다른 시점까지 포함해서, 관계 이름마다 마지막으로 고른 색.
 * 새 관계를 만들 때 같은 이름이면 이 색을 먼저 제안한다.
 */
public record SnapshotDetail(Long id, long rev, Long mapId, String name, Integer episode, String relationsText,
                             List<RelationDto> relations, List<CardDto> cards, Map<String, String> labelColors) {}
