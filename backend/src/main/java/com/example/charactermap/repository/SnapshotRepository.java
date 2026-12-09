package com.example.charactermap.repository;

import com.example.charactermap.common.NotFoundException;
import com.example.charactermap.domain.Snapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface SnapshotRepository extends JpaRepository<Snapshot, Long> {
    /** 이 Snapshot가 속한 관계도 id (권한 확인용). */
    @Query("select x.map.id from Snapshot x where x.id = :id")
    Optional<Long> mapIdOf(Long id);

    default Snapshot getOrThrow(Long id) {
        return findById(id).orElseThrow(() -> new NotFoundException("시점이 없어요: " + id));
    }
}
