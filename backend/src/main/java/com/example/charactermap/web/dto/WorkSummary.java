package com.example.charactermap.web.dto;

import com.example.charactermap.domain.Snapshot;
import com.example.charactermap.domain.Work;

/**
 * 작품 목록·검색 한 줄.
 * mapCount: 이 작품의 관계도 수. 공유·복사(정책 5장)가 생기기 전에는 작품 하나에 관계도가 하나라서 늘 1이다.
 * latestSnapshot: 가장 나중 시점 이름.
 */
public record WorkSummary(Long id, String title, String genre, int mapCount, String latestSnapshot) {
    public static WorkSummary of(Work w) {
        Snapshot last = w.latestSnapshot();
        return new WorkSummary(w.getId(), w.getTitle(), w.getGenre(), 1, last == null ? null : last.getName());
    }
}
