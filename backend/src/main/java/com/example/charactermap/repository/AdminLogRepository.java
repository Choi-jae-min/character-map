package com.example.charactermap.repository;

import com.example.charactermap.domain.AdminLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AdminLogRepository extends JpaRepository<AdminLog, Long> {
    List<AdminLog> findByMapIdOrderByCreatedAtAsc(Long mapId);
}
