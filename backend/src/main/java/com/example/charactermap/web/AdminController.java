package com.example.charactermap.web;

import com.example.charactermap.domain.AdminLog;
import com.example.charactermap.security.CurrentUser;
import com.example.charactermap.service.AdminService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 운영자만 (/api/admin/**는 SecurityConfig가 ADMIN만 들여보낸다). 정책 16장.
 * 운영자는 내용을 고치지 않는다: 공개 범위 바꾸기·신고로 내림·작품 정보 고치기 API는 없다 (2026-12-10 결정).
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService admin;

    public AdminController(AdminService admin) {
        this.admin = admin;
    }

    @GetMapping("/maps/{id}/log")
    public List<Entry> log(@PathVariable Long id) {
        return admin.log(id).stream().map(Entry::of).toList();
    }

    public record Entry(Long adminId, String action, String reason, LocalDateTime at) {
        static Entry of(AdminLog l) {
            return new Entry(l.getAdminId(), l.getAction().name().toLowerCase(), l.getReason(), l.getCreatedAt());
        }
    }
}
