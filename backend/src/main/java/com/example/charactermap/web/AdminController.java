package com.example.charactermap.web;

import com.example.charactermap.domain.AdminLog;
import com.example.charactermap.security.CurrentUser;
import com.example.charactermap.service.AdminService;
import com.example.charactermap.web.dto.Requests.Reason;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/** 운영자만 (/api/admin/**는 SecurityConfig가 ADMIN만 들여보낸다). 정책 16장. */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService admin;

    public AdminController(AdminService admin) {
        this.admin = admin;
    }

    /** 신고로 내림 */
    @PostMapping("/maps/{id}/hide")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void hide(@PathVariable Long id, @RequestBody Reason body) {
        admin.hide(id, body.reason(), CurrentUser.require().id());
    }

    /** 풀어 줌 (비공개로 돌아감) */
    @PostMapping("/maps/{id}/unhide")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unhide(@PathVariable Long id, @RequestBody(required = false) Reason body) {
        admin.unhide(id, body == null ? null : body.reason(), CurrentUser.require().id());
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
