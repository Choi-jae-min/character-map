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

    @Query("select m.seat from MapMember m where m.map.id = :mapId")
    List<Short> seatsOf(Long mapId);

    /** 내가 공동작업자로 들어간 관계도들 (최근에 고친 순). */
    @Query("select m.map from MapMember m where m.account.id = :accountId order by m.map.updatedAt desc")
    List<com.example.charactermap.domain.RelMap> mapsOf(Long accountId);

    @Modifying
    @Query("delete from MapMember m where m.account.id = :accountId")
    void deleteByAccountId(Long accountId);
}
