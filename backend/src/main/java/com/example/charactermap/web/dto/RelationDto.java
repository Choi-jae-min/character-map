package com.example.charactermap.web.dto;

import com.example.charactermap.domain.RelationLine;

/** 관계 한 줄. id는 고정이고 rev는 고친 번호. color는 색 이름(blue, orange …) 또는 "#rrggbb". */
public record RelationDto(Long id, long rev, String a, String b, String kind, String label, String color, boolean starred,
                          String status) {
    public static RelationDto of(RelationLine r) {
        return new RelationDto(r.getId(), r.getRev(), r.getFromName(), r.getToName(), r.getKind(), r.getLabel(), r.getColor(),
                r.isStarred(), r.getStatus());
    }
}
