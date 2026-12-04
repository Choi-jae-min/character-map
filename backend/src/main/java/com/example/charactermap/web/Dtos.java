package com.example.charactermap.web;

import com.example.charactermap.domain.CharacterCard;
import com.example.charactermap.domain.Snapshot;
import com.example.charactermap.domain.Work;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

/** API에서 주고받는 JSON 모양. 엔티티를 그대로 내보내지 않으려고 따로 둔다. */
public final class Dtos {
    private Dtos() {}

    public record WorkSummary(Long id, String title) {
        public static WorkSummary of(Work w) { return new WorkSummary(w.getId(), w.getTitle()); }
    }

    public record SnapshotSummary(Long id, String name) {
        public static SnapshotSummary of(Snapshot s) { return new SnapshotSummary(s.getId(), s.getName()); }
    }

    public record WorkDetail(Long id, String title, List<SnapshotSummary> snapshots) {
        public static WorkDetail of(Work w) {
            return new WorkDetail(w.getId(), w.getTitle(), w.getSnapshots().stream().map(SnapshotSummary::of).toList());
        }
    }

    public record CardDto(String name, Double x, Double y, String description, String badges) {
        public static CardDto of(CharacterCard c) {
            return new CardDto(c.getName(), c.getX(), c.getY(), c.getDescription(), c.getBadges());
        }
    }

    public record SnapshotDetail(Long id, Long workId, String name, String relationsText, List<CardDto> cards) {
        public static SnapshotDetail of(Snapshot s) {
            return new SnapshotDetail(s.getId(), s.getWork().getId(), s.getName(), s.getRelationsText(),
                    s.getCards().stream().map(CardDto::of).toList());
        }
    }

    public record CreateWork(@NotBlank String title) {}
    public record RenameWork(@NotBlank String title) {}
    public record UpdateText(String relationsText) {}
    public record Position(@NotBlank String name, Double x, Double y) {}
}
