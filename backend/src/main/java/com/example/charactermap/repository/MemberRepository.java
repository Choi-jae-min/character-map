package com.example.charactermap.repository;

import com.example.charactermap.domain.MapMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface MemberRepository extends JpaRepository<MapMember, Long> {
    boolean existsByMapIdAndAccountId(Long mapId, Long accountId);

    Optional<MapMember> findByMapIdAndAccountId(Long mapId, Long accountId);

    List<MapMember> findByMapIdOrderByJoinedAtAsc(Long mapId);

    List<MapMember> findByAccountId(Long accountId);

    long countByMapId(Long mapId);

    @Modifying
    @Query("delete from MapMember m where m.account.id = :accountId")
    void deleteByAccountId(Long accountId);
}
