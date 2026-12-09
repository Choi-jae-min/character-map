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

    /** 신고로 내림: 공개에서 바로 빠지고 작성자는 다시 공개할 수 없다. 작성자에게 메일로 알린다. */
    public void hide(Long mapId, String reason, Long adminId) {
        if (reason == null || reason.isBlank()) throw new BadRequestException("내리는 사유를 적어 주세요.");
        String why = reason.strip();
        if (why.length() > 500) throw new BadRequestException("사유는 500자까지예요.");
        RelMap m = maps.getOrThrow(mapId);
        m.hide(why);
        logs.save(new AdminLog(adminId, mapId, Action.HIDE, why));
        events.publishEvent(AccessChanged.outsiders(mapId));
        if (m.getOwner().getEmail() != null) {
            outbox.send(m.getOwner().getEmail(), "신고로 관계도 공개가 멈췄어요",
                    "\"" + m.getWork().getTitle() + "\" 관계도의 전체 공개를 멈췄어요.\n\n사유: " + why + "\n\n"
                            + "내용과 사진은 지우지 않았고, 멤버는 계속 고칠 수 있어요.\n"
                            + "권리가 있다는 자료가 있으면 운영 연락처로 다시 올려 달라고 요청해 주세요.\n"
                            + outbox.link("/maps/" + mapId));
        }
    }

    /** 풀어 줌: 공개 범위는 비공개로 돌아가고 작성자가 다시 공개로 바꾼다. */
    public void unhide(Long mapId, String reason, Long adminId) {
        RelMap m = maps.getOrThrow(mapId);
        if (!m.isHidden()) throw new BadRequestException("내려가 있지 않은 관계도예요.");
        m.unhide();
        logs.save(new AdminLog(adminId, mapId, Action.UNHIDE, reason == null || reason.isBlank() ? null : reason.strip()));
    }

    @Transactional(readOnly = true)
    public List<AdminLog> log(Long mapId) {
        return logs.findByMapIdOrderByCreatedAtAsc(mapId);
    }
}
