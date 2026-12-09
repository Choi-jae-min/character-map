package com.example.charactermap.security;

import com.example.charactermap.domain.Account;

import java.io.Serializable;

/** 세션에 담는 로그인한 사람. authVersion이 계정의 값과 다르면 그 세션은 끊긴다. */
public record Login(long id, String username, boolean admin, int authVersion) implements Serializable {
    public static Login of(Account a) {
        return new Login(a.getId(), a.getUsername(), a.isAdmin(), a.getAuthVersion());
    }
}
