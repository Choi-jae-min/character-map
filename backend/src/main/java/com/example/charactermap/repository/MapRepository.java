package com.example.charactermap.repository;

import com.example.charactermap.common.NotFoundException;
import com.example.charactermap.domain.RelMap;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface MapRepository extends JpaRepository<RelMap, Long> {
    List<RelMap> findAllByOrderByUpdatedAtDesc();

    List<RelMap> findByWorkIdOrderByUpdatedAtDesc(Long workId);

    List<RelMap> findByOwnerIdOrderByUpdatedAtDesc(Long ownerId);

    /** 작품 페이지: 전체 공개이고 신고로 내려가지 않은 관계도. */
    @Query("select m from RelMap m where m.work.id = :workId and m.visibility = com.example.charactermap.domain.Visibility.PUBLIC and m.hiddenAt is null")
    List<RelMap> findOpenByWork(Long workId);

    @Query("select count(m) from RelMap m where m.work.id = :workId and m.visibility = com.example.charactermap.domain.Visibility.PUBLIC and m.hiddenAt is null")
    int countOpenByWork(Long workId);

    /** 관계도 행을 잠근다 (SELECT … FOR UPDATE). 정원 확인·연산 순서를 한 번에 하나씩. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from RelMap m where m.id = :id")
    Optional<RelMap> lockById(Long id);

    default RelMap getOrThrow(Long id) {
        return findById(id).orElseThrow(() -> new NotFoundException("관계도가 없어요: " + id));
    }
}
