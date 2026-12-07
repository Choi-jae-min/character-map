package com.example.charactermap.repository;

import com.example.charactermap.common.NotFoundException;
import com.example.charactermap.domain.Affiliation;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AffiliationRepository extends JpaRepository<Affiliation, Long> {
    default Affiliation getOrThrow(Long id) {
        return findById(id).orElseThrow(() -> new NotFoundException("소속이 없어요: " + id));
    }
}
