package com.example.charactermap.web.dto;

import java.util.List;

/** 계정 요청·응답 모양 (정책 13~15장). */
public final class AccountDtos {
    private AccountDtos() {}

    public record SignUp(String username, String password, String email, Boolean ageConfirmed, Boolean termsAgreed,
                         String termsVersion) {}

    public record LoginForm(String username, String password) {}

    public record Token(String token) {}

    public record Email(String email) {}

    public record Reset(String token, String password) {}

    public record Password(String password) {}

    /** 로그인한 사람. 비회원이면 user가 null. termsVersion은 가입 화면이 보내야 하는 약관 버전. */
    public record Me(User user, String termsVersion) {}

    public record User(long id, String username, boolean admin) {}

    /** 계정 화면·탈퇴 안내: 지울 관계도 수, 공동작업자가 있는 관계도. */
    public record AccountInfo(String username, String email, boolean admin, int ownedMaps, List<SharedMap> shared) {}

    public record SharedMap(Long mapId, String title, List<String> members) {}
}
