package com.example.charactermap.repository;

import com.example.charactermap.domain.MapOp;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OpRepository extends JpaRepository<MapOp, Long> {
    Optional<MapOp> findByMapIdAndAccountIdAndClientOpId(Long mapId, Long accountId, String clientOpId);

    /** after 다음부터 순서대로 */
    List<MapOp> findByMapIdAndSeqGreaterThanOrderBySeqAsc(Long mapId, long after, Limit limit);

    /** 이 줄을 마지막으로 고친 연산 */
    Optional<MapOp> findFirstByMapIdAndTargetOrderBySeqDesc(Long mapId, String target);
}
