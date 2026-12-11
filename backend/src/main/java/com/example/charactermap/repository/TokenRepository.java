package com.example.charactermap.repository;

import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.AccountToken;
import com.example.charactermap.domain.AccountToken.Kind;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Optional;

public interface TokenRepository extends JpaRepository<AccountToken, Long> {
    Optional<AccountToken> findByTokenHashAndKind(String tokenHash, Kind kind);

    /** 새 토큰을 만들 때 앞서 보낸 같은 종류의 토큰을 못 쓰게 한다. */
    @Modifying
    @Query("update AccountToken t set t.usedAt = :now where t.account = :account and t.kind = :kind and t.usedAt is null")
    int retire(Account account, Kind kind, LocalDateTime now);

    @Modifying
    @Query("delete from AccountToken t where t.account = :account")
    void deleteByAccount(Account account);

    /** 다 쓴 토큰과 만료된 토큰을 지운다. cutoff 이전에 쓰였거나 만료된 것만. */
    @Modifying
    @Query("delete from AccountToken t where t.usedAt < :cutoff or t.expiresAt < :cutoff")
    int deleteStale(LocalDateTime cutoff);
}
