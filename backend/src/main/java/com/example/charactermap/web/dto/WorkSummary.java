package com.example.charactermap.web.dto;

/**
 * 작품 목록·검색 한 줄.
 * mapCount: 이 작품의 관계도 수.
 * latestSnapshot, mapId: 가장 최근에 고친 관계도의 마지막 시점 이름과 그 관계도 id (관계도가 없으면 null).
 */
public record WorkSummary(Long id, String title, String genre, int mapCount, String latestSnapshot, Long mapId) {}
