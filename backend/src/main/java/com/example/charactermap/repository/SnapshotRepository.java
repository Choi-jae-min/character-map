package com.example.charactermap.repository;

import com.example.charactermap.common.NotFoundException;
import com.example.charactermap.domain.Snapshot;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SnapshotRepository extends JpaRepository<Snapshot, Long> {
    default Snapshot getOrThrow(Long id) {
        return findById(id).orElseThrow(() -> new NotFoundException("시점이 없어요: " + id));
    }
}
