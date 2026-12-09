package com.example.charactermap.service;

import com.example.charactermap.common.ApiError;
import com.example.charactermap.common.NotFoundException;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Visibility;
import com.example.charactermap.repository.AffiliationRepository;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.repository.MemberRepository;
import com.example.charactermap.repository.SnapshotRepository;
import com.example.charactermap.security.CurrentUser;
import com.example.charactermap.security.Login;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관계도마다 누가 무엇을 할 수 있는지 (정책 5장 권한 표).
 * - 볼 수 없는 관계도는 있는지조차 알리지 않게 404
 * - 볼 수는 있지만 고칠 수 없으면 403, 비회원이 고치려 하면 401
 * 운영자도 남의 비공개 관계도는 볼 수 없다.
 */
@Component
@Transactional(readOnly = true)
public class AccessGuard {
    public enum Role {
        OWNER, EDITOR, VIEWER, NONE;

        public boolean canEdit() { return this == OWNER || this == EDITOR; }
        public boolean canRead() { return this != NONE; }
    }

    private final MapRepository maps;
    private final MemberRepository members;
    private final SnapshotRepository snapshots;
    private final AffiliationRepository affiliations;

    public AccessGuard(MapRepository maps, MemberRepository members, SnapshotRepository snapshots,
                       AffiliationRepository affiliations) {
        this.maps = maps;
        this.members = members;
        this.snapshots = snapshots;
        this.affiliations = affiliations;
    }

    public Role role(RelMap m, Long userId) {
        if (userId != null) {
            if (m.getOwner().getId().equals(userId)) return Role.OWNER;
            if (members.existsByMapIdAndAccountId(m.getId(), userId)) return Role.EDITOR;
        }
        return m.getVisibility() == Visibility.PUBLIC ? Role.VIEWER : Role.NONE;
    }

    public Role role(Long mapId) {
        return role(maps.getOrThrow(mapId), CurrentUser.idOrNull());
    }

    /** 볼 수 있으면 역할을, 아니면 404. */
    public Role read(Long mapId) {
        RelMap m = maps.getOrThrow(mapId);
        Role r = role(m, CurrentUser.idOrNull());
        if (!r.canRead()) throw new NotFoundException("관계도가 없어요: " + mapId);
        return r;
    }

    public Role edit(Long mapId) {
        Login login = CurrentUser.get().orElse(null);
        RelMap m = maps.getOrThrow(mapId);
        Role r = role(m, login == null ? null : login.id());
        if (r.canEdit()) return r;
        if (!r.canRead()) throw new NotFoundException("관계도가 없어요: " + mapId);
        if (login == null) throw ApiError.loginRequired();
        throw ApiError.forbidden("이 관계도를 고칠 권한이 없어요.");
    }

    public void own(Long mapId) {
        if (edit(mapId) != Role.OWNER) throw ApiError.forbidden("작성자만 할 수 있어요.");
    }

    public long mapOfSnapshot(Long snapshotId) {
        return snapshots.mapIdOf(snapshotId).orElseThrow(() -> new NotFoundException("시점이 없어요: " + snapshotId));
    }

    public long mapOfAffiliation(Long affiliationId) {
        return affiliations.mapIdOf(affiliationId).orElseThrow(() -> new NotFoundException("소속이 없어요: " + affiliationId));
    }

    public Role readSnapshot(Long snapshotId) { return read(mapOfSnapshot(snapshotId)); }

    public Role editSnapshot(Long snapshotId) { return edit(mapOfSnapshot(snapshotId)); }

    public Role editAffiliation(Long affiliationId) { return edit(mapOfAffiliation(affiliationId)); }

    public static void requireAdmin() {
        if (!CurrentUser.require().admin()) throw ApiError.forbidden("운영자만 할 수 있어요.");
    }
}
