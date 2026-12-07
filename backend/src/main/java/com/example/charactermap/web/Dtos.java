package com.example.charactermap.web;

import com.example.charactermap.domain.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import java.util.Map;

/** API에서 주고받는 JSON 모양. 엔티티를 그대로 내보내지 않으려고 따로 둔다. */
public final class Dtos {
    private Dtos() {}

    public record WorkSummary(Long id, String title) {
        public static WorkSummary of(Work w) { return new WorkSummary(w.getId(), w.getTitle()); }
    }

    public record SnapshotSummary(Long id, String name) {
        public static SnapshotSummary of(Snapshot s) { return new SnapshotSummary(s.getId(), s.getName()); }
    }

    public record AffiliationDto(Long id, String name) {
        public static AffiliationDto of(Affiliation a) { return new AffiliationDto(a.getId(), a.getName()); }
    }

    public record WorkDetail(Long id, String title, List<SnapshotSummary> snapshots, List<AffiliationDto> affiliations) {
        public static WorkDetail of(Work w) {
            return new WorkDetail(w.getId(), w.getTitle(),
                    w.getSnapshots().stream().map(SnapshotSummary::of).toList(),
                    w.getAffiliations().stream().map(AffiliationDto::of).toList());
        }
    }

    public record CardDto(String name, Double x, Double y, String description, String badges,
                          Boolean main, List<Long> affiliations, Integer photoVersion) {
        public static CardDto of(CharacterCard c) {
            return new CardDto(c.getName(), c.getX(), c.getY(), c.getDescription(), c.getBadges(),
                    c.getMainOverride(), List.copyOf(c.getAffiliationIds()), c.getPhotoVersion());
        }
    }

    public record RelationDto(
            @NotBlank String a,
            @NotBlank String b,
            @Pattern(regexp = "one|both|none") String kind,
            @NotBlank String label,
            @Pattern(regexp = "[a-z]+|#[0-9a-fA-F]{6}") String color,
            boolean starred,
            @Pattern(regexp = "open|secret|ended") String status) {
        public static RelationDto of(RelationLine r) {
            return new RelationDto(r.getFromName(), r.getToName(), r.getKind(), r.getLabel(), r.getColor(),
                    r.isStarred(), r.getStatus());
        }
    }

    /**
     * labelColors: 같은 작품의 다른 시점까지 포함해서, 관계 이름마다 마지막으로 고른 색.
     * 새 관계를 만들 때 같은 이름이면 이 색을 먼저 제안한다.
     */
    public record SnapshotDetail(Long id, Long workId, String name, String relationsText,
                                 List<RelationDto> relations, List<CardDto> cards, Map<String, String> labelColors) {}

    public record CreateWork(@NotBlank String title) {}
    public record RenameWork(@NotBlank String title) {}
    public record CreateSnapshot(@NotBlank String name, Long copyFrom) {}
    public record RenameSnapshot(@NotBlank String name) {}
    public record UpdateText(String relationsText) {}
    public record Position(@NotBlank String name, Double x, Double y) {}
    public record UpdateCard(@NotBlank String name, String description, String badges, Boolean main, List<Long> affiliations) {}
    public record AffiliationName(@NotBlank String name) {}
}
