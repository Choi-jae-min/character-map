package com.example.charactermap.repository;

import com.example.charactermap.common.NotFoundException;
import com.example.charactermap.domain.RelMap;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MapRepository extends JpaRepository<RelMap, Long> {
    List<RelMap> findAllByOrderByUpdatedAtDesc();

    List<RelMap> findByWorkIdOrderByUpdatedAtDesc(Long workId);

    List<RelMap> findByOwnerIdOrderByUpdatedAtDesc(Long ownerId);

    default RelMap getOrThrow(Long id) {
        return findById(id).orElseThrow(() -> new NotFoundException("관계도가 없어요: " + id));
    }
}
