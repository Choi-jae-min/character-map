package com.example.charactermap.web.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

/** 요청 본문 모양. 작은 record라 한 파일에 모아 둔다. */
public final class Requests {
    private Requests() {}

    public record Title(@NotBlank String title) {}

    public record Name(@NotBlank String name) {}

    /** copyFrom이 있으면 그 시점을 복사해서 만든다. */
    public record CreateSnapshot(@NotBlank String name, Long copyFrom) {}

    public record RelationsText(String relationsText) {}

    public record Position(@NotBlank String name, Double x, Double y) {}

    public record UpdateCard(@NotBlank String name, String description, String badges, Boolean main, List<Long> affiliations) {}
}
