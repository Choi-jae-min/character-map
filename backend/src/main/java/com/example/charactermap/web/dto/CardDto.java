package com.example.charactermap.web.dto;

import com.example.charactermap.domain.CharacterCard;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 인물 카드. main이 null이면 주요 인물을 관계 수로 자동으로 정한다. id·rev는 한 줄 단위 편집용.
 * 사진은 바이트를 넣지 않는다: 있는지(hasPhoto), 번호(photoVersion), 받을 주소(photoUrl)만.
 * 사진 자체는 photoUrl로 한 장씩 따로 받는다 (권한 확인은 그 요청에서 다시 한다).
 */
public record CardDto(Long id, long rev, String name, Double x, Double y, String description, String badges,
                      Boolean main, List<Long> affiliations, Integer photoVersion, boolean hasPhoto, String photoUrl) {
    public static CardDto of(CharacterCard c) {
        Integer v = c.getPhotoVersion();
        String url = v == null ? null : "/api/snapshots/" + c.getSnapshot().getId() + "/photo?name="
                + URLEncoder.encode(c.getName(), StandardCharsets.UTF_8).replace("+", "%20") + "&v=" + v;
        return new CardDto(c.getId(), c.getRev(), c.getName(), c.getX(), c.getY(), c.getDescription(), c.getBadges(),
                c.getMainOverride(), List.copyOf(c.getAffiliationIds()), v, v != null, url);
    }
}
