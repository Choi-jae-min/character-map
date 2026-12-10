package com.example.charactermap.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 요청 본문 모양. 작은 record라 한 파일에 모아 둔다. */
public final class Requests {
    private Requests() {}

    public record Title(@NotBlank String title) {}

    /** 새 작품. 장르는 선택. */
    public record CreateWork(@NotBlank @Size(max = 255) String title, @Size(max = 40) String genre) {}

    /** 작품 정보 고치기. null이면 그대로, genre ""이면 장르 없음. */
    public record UpdateWork(@Size(max = 255) String title, @Size(max = 40) String genre) {}

    /** 작품 고치기. 보낸 칸만 바꾼다. title은 비울 수 없고, genre를 ""로 보내면 장르를 지운다. */

    /** 새 관계도. 작품을 먼저 고르거나 만든 뒤 그 작품 id로 만든다. */
    public record CreateMap(@NotNull Long workId) {}

    /** 운영자 처리 사유 */
    public record Reason(String reason) {}
}
