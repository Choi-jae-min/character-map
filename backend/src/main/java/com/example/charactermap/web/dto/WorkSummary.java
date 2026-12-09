package com.example.charactermap.web.dto;

/**
 * 작품 목록·검색 한 줄.
 * mapCount: 이 작품의 전체 공개 관계도 수. 비공개 관계도는 세지도, 시점 이름을 보여 주지도 않는다.
 * thumb: 가장 최근에 고친 전체 공개 관계도의 이름 없는 모양 (정책 8장). 공개 관계도가 없으면 null.
 */
public record WorkSummary(Long id, String title, String genre, int mapCount, MapThumb thumb) {}
