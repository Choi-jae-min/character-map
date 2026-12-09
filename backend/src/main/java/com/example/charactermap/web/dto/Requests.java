package com.example.charactermap.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 요청 본문 모양. 작은 record라 한 파일에 모아 둔다. */
public final class Requests {
    private Requests() {}

    public record Title(@NotBlank String title) {}

    /** 새 작품. 장르는 선택. */
    public record CreateWork(@NotBlank String title, @Size(max = 40) String genre) {}

    /** 작품 고치기. 보낸 칸만 바꾼다. title은 비울 수 없고, genre를 ""로 보내면 장르를 지운다. */
    public record UpdateWork(String title, @Size(max = 40) String genre) {}

    public record Name(@NotBlank String name) {}

    /** 새 관계도. 작품을 먼저 고르거나 만든 뒤 그 작품 id로 만든다. */
    public record CreateMap(@NotNull Long workId) {}

    /** copyFrom이 있으면 그 시점을 복사해서 만든다. episode는 몇 화까지 (선택). */
    public record CreateSnapshot(@NotBlank String name, Long copyFrom, @PositiveOrZero Integer episode) {}

    /** 시점 고치기. 보낸 칸만 바꾼다. clearEpisode가 true면 회차를 비운다. */
    public record UpdateSnapshot(@Size(min = 1) String name, @PositiveOrZero Integer episode, Boolean clearEpisode) {}

    public record RelationsText(String relationsText) {}

    public record Position(@NotBlank String name, Double x, Double y) {}

    public record UpdateCard(@NotBlank String name, String description, String badges, Boolean main, List<Long> affiliations) {}

    /** 운영자 처리 사유 */
    public record Reason(String reason) {}
}
