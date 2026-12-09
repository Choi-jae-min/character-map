package com.example.charactermap.web.dto;

import com.example.charactermap.domain.CharacterCard;

import java.util.List;

/** 인물 카드. main이 null이면 주요 인물을 관계 수로 자동으로 정한다. id·rev는 한 줄 단위 편집용. */
public record CardDto(Long id, long rev, String name, Double x, Double y, String description, String badges,
                      Boolean main, List<Long> affiliations, Integer photoVersion) {
    public static CardDto of(CharacterCard c) {
        return new CardDto(c.getId(), c.getRev(), c.getName(), c.getX(), c.getY(), c.getDescription(), c.getBadges(),
                c.getMainOverride(), List.copyOf(c.getAffiliationIds()), c.getPhotoVersion());
    }
}
