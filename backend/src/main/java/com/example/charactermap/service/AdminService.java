package com.example.charactermap.service;

import com.example.charactermap.common.BadRequestException;
import com.example.charactermap.domain.AdminLog;
import com.example.charactermap.domain.AdminLog.Action;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.mail.Outbox;
import com.example.charactermap.repository.AdminLogRepository;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.share.AccessChanged;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 운영자 처리 (정책 16장): 신고된 관계도를 내리고 푼다. 처리한 운영자·때·사유를 남긴다.
 * 운영자도 관계도 내용은 열어 보지 않는다. 여기서는 상태만 바꾼다.
 */
@Service
@Transactional
public class AdminService {
    private final MapRepository maps;
    private final AdminLogRepository logs;
    private final Outbox outbox;
    private final ApplicationEventPublisher events;

    public AdminService(MapRepository maps, AdminLogRepository logs, Outbox outbox, ApplicationEventPublisher events) {
        this.maps = maps;
        this.logs = logs;
        this.outbox = outbox;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<AdminLog> log(Long mapId) {
        return logs.findByMapIdOrderByCreatedAtAsc(mapId);
    }
}
