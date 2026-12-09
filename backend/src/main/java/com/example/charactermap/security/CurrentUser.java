package com.example.charactermap.security;

import com.example.charactermap.common.ApiError;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/** 지금 요청을 보낸 사람. 비회원이면 비어 있다. */
public final class CurrentUser {
    private CurrentUser() {}

    public static Optional<Login> get() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a != null && a.getPrincipal() instanceof Login l ? Optional.of(l) : Optional.empty();
    }

    public static Login require() {
        return get().orElseThrow(ApiError::loginRequired);
    }

    public static Long idOrNull() {
        return get().map(Login::id).orElse(null);
    }
}
