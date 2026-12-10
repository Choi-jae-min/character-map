package com.example.charactermap.repository;

import com.example.charactermap.common.NotFoundException;
import com.example.charactermap.domain.Work;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WorkRepository extends JpaRepository<Work, Long> {
    List<Work> findAllByOrderByCreatedAtAsc();

    List<Work> findByOwnerId(Long ownerId);

    List<Work> findByTitleContainingIgnoreCaseOrderByCreatedAtAsc(String q);

    default Work getOrThrow(Long id) {
        return findById(id).orElseThrow(() -> new NotFoundException("작품이 없어요: " + id));
    }
}
