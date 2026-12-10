package com.example.charactermap.repository;

import com.example.charactermap.domain.AdminRemoval;
import org.springframework.data.repository.Repository;

import java.util.List;

/**
 * 강제 삭제 기록: 덧붙이기와 읽기만. JpaRepository를 쓰지 않아 delete·deleteAll 같은 메서드가 아예 없다.
 * 이 기록을 쓰거나 고치는 HTTP API도 없다 (AdminService가 삭제와 같은 트랜잭션에서만 남긴다).
 */
public interface AdminRemovalRepository extends Repository<AdminRemoval, Long> {
    AdminRemoval save(AdminRemoval r);

    List<AdminRemoval> findAllByOrderByIdDesc();

    List<AdminRemoval> findByMapIdOrderByIdAsc(Long mapId);

    long count();
}
