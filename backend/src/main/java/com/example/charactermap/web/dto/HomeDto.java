package com.example.charactermap.web.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 홈 화면 "내 관계도" (정책 11장). 로그인 전이라 모든 작품이 내 관계도다 (정책 12장). */
public record HomeDto(Stats stats, List<MyMap> maps) {
    /** 그린 인물·적은 관계·작품 수. 작품마다 최근에 고친 시점 하나를 센다. */
    public record Stats(int people, int relations, int works) {}

    /**
     * 내 관계도 카드 하나 = 작품 하나와 그 작품에서 최근에 고친 시점.
     * visibility: 공개 범위(정책 5장)가 생기기 전에는 늘 "private".
     */
    public record MyMap(Long workId, String title, String genre, Long snapshotId, String snapshotName,
                        int people, int relations, LocalDateTime updatedAt, String visibility) {}
}
