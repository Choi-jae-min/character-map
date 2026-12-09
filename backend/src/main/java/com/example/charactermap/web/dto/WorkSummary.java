package com.example.charactermap.web.dto;

/**
 * 작품 목록·검색 한 줄.
 * mapCount: 이 작품의 전체 공개 관계도 수. 비공개 관계도는 세지도, 시점 이름을 보여 주지도 않는다.
 */
public record WorkSummary(Long id, String title, String genre, int mapCount) {}
