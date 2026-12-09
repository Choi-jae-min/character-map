package com.example.charactermap.web.dto;

import java.util.List;

/**
 * 한 줄 단위 편집 연산 하나 (POST /api/maps/{id}/ops, 정책 5장).
 * clientOpId: 화면이 정한 번호. 같은 번호를 두 번 보내도 한 번만 반영된다.
 * type마다 쓰는 칸이 다르다 (docs/api/openapi.yaml Op 참고). rev는 내가 보던 고친 번호.
 */
public record Op(
        String clientOpId,
        String type,
        Long id,
        Long rev,
        Long snapshotId,
        // 관계
        String a, String b, String kind, String label, String color, Boolean starred, String status,
        // 인물 카드·소속·시점
        String name, String description, String badges, Boolean main, List<Long> affiliations,
        // 위치
        Double x, Double y,
        // 시점
        Long copyFrom, Integer episode, Boolean clearEpisode, Boolean clearText,
        // main을 자동(관계 수로 정함)으로 되돌림
        Boolean clearMain) {}
