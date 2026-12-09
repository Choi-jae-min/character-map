package com.example.charactermap.web.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 홈 화면 "내 관계도" (정책 11장). */
public record HomeDto(Stats stats, List<MyMap> maps) {
    /** 그린 인물·적은 관계·작품 수. 관계도마다 최근에 고친 시점 하나를 센다. */
    public record Stats(int people, int relations, int works) {}

    /**
     * 내 관계도 카드 하나 = 관계도 하나와 그 관계도에서 최근에 고친 시점.
     * visibility: "private" · "public" (정책 5장).
     */
    public record MyMap(Long mapId, Long workId, String title, String genre, Long snapshotId, String snapshotName,
                        Integer episode, int people, int relations, LocalDateTime updatedAt, String visibility) {}
}
