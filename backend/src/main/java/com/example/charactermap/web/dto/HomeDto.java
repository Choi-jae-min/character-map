package com.example.charactermap.web.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 홈 화면 (정책 11장): 내 관계도(작성자), 참여 중(공동작업자), 받은 초대.
 * 비회원이면 셋 다 비어 있다.
 */
public record HomeDto(Stats stats, List<MyMap> maps, List<MyMap> joined, List<ShareDtos.InviteCard> invites) {
    /** 그린 인물·적은 관계·작품 수. 관계도마다 최근에 고친 시점 하나를 센다. */
    public record Stats(int people, int relations, int works) {}

    /**
     * 내 관계도 카드 하나 = 관계도 하나와 그 관계도에서 최근에 고친 시점.
     * visibility: "private" · "public" (정책 5장). owner: 작성자 아이디 ("참여 중"에 보여 줌).
     * hidden: 신고로 내려가 있으면 true. thumb: 그 시점의 이름 없는 모양 (디자인 14장 "관계도 썸네일").
     */
    public record MyMap(Long mapId, Long workId, String title, String genre, Long snapshotId, String snapshotName,
                        Integer episode, int people, int relations, LocalDateTime updatedAt, String visibility,
                        String owner, boolean hidden, MapThumb thumb) {}
}
