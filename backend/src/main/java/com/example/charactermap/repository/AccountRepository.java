package com.example.charactermap.repository;

import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.Account.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {
    Optional<Account> findByUsername(String username);

    Optional<Account> findByEmail(String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    Optional<Account> findFirstByRoleOrderByIdAsc(Role role);

    /**
     * 기한 안에 이메일 인증을 안 한 회원 계정을 지운다. 운영자·인증한 계정은 건드리지 않는다.
     * 관계도·작품을 가진 계정은 남긴다 (인증 전엔 로그인을 못 해 가질 수 없지만 혹시 몰라).
     * 토큰·참여·초대는 DB가 함께 지우고(ON DELETE CASCADE), 기록은 비운다(SET NULL).
     */
    @Modifying
    @Query("""
            delete from Account a
            where a.role = :role and a.emailVerifiedAt is null and a.createdAt < :cutoff
              and not exists (select 1 from RelMap m where m.owner.id = a.id)
              and not exists (select 1 from Work w where w.owner.id = a.id)
            """)
    int deleteUnverified(Role role, LocalDateTime cutoff);
}
