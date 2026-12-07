package com.example.charactermap.web.dto;

import com.example.charactermap.domain.RelationLine;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 관계 한 줄. color는 색 이름(blue, orange …) 또는 "#rrggbb". */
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
