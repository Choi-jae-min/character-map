package com.example.charactermap.repository;

import com.example.charactermap.common.NotFoundException;
import com.example.charactermap.domain.Affiliation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface AffiliationRepository extends JpaRepository<Affiliation, Long> {
    /** 이 Affiliation가 속한 관계도 id (권한 확인용). */
    @Query("select x.map.id from Affiliation x where x.id = :id")
    Optional<Long> mapIdOf(Long id);

    default Affiliation getOrThrow(Long id) {
        return findById(id).orElseThrow(() -> new NotFoundException("소속이 없어요: " + id));
    }
}
