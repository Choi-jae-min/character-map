package com.example.charactermap.service;

import com.example.charactermap.common.ApiError;
import com.example.charactermap.common.NotFoundException;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.repository.AffiliationRepository;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.repository.MemberRepository;
import com.example.charactermap.repository.SnapshotRepository;
import com.example.charactermap.security.CurrentUser;
import com.example.charactermap.security.Login;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관계도마다 누가 무엇을 할 수 있는지 (정책 5장 권한 표, 2026-12-10 결정).
 * - 볼 수 없는 관계도는 있는지조차 알리지 않게 404
 * - 볼 수는 있지만 고칠 수 없으면 403, 비회원이 고치려 하면 401
 * - 운영자(ADMIN)는 모든 관계도를 볼 수 있지만 고칠 수는 없다. 운영자가 쓰는 건 강제 삭제(AdminService)뿐이다.
 *   운영자 계정이 그 관계도의 작성자·공동작업자여도 운영자 역할이 먼저다: 고치기·연산·실시간 연결 모두 403.
 * 신고로 내린 관계도는 비공개처럼 동작한다 (9장).
 */
@Component
@Transactional(readOnly = true)
public class AccessGuard {
    public enum Role {
        OWNER, EDITOR, VIEWER, ADMIN, NONE;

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

    public Role role(RelMap m, Login login) {
        if (login != null) {
            if (login.admin()) return Role.ADMIN; // 작성자·멤버여도 운영자는 읽기만
            if (m.getOwner().getId().equals(login.id())) return Role.OWNER;
            if (members.existsByMapIdAndAccountId(m.getId(), login.id())) return Role.EDITOR;
        }
        return m.isOpen() ? Role.VIEWER : Role.NONE;
    }

    public Role role(Long mapId) {
        return role(maps.getOrThrow(mapId), CurrentUser.get().orElse(null));
    }

    /** 볼 수 있으면 역할을, 아니면 404. */
    public Role read(Long mapId) {
        RelMap m = maps.getOrThrow(mapId);
        Role r = role(m, CurrentUser.get().orElse(null));
        if (!r.canRead()) throw new NotFoundException("관계도가 없어요: " + mapId);
        return r;
    }

    public Role edit(Long mapId) {
        Login login = CurrentUser.get().orElse(null);
        RelMap m = maps.getOrThrow(mapId);
        Role r = role(m, login);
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

    /** 운영자 계정은 내용을 만들거나 고치지 않는다 (작품·관계도 만들기, 초대 받기 포함). */
    public static void requireNotAdmin() {
        if (CurrentUser.require().admin()) throw ApiError.forbidden("운영자 계정은 내용을 만들거나 고칠 수 없어요.");
    }

    public static void requireAdmin() {
        if (!CurrentUser.require().admin()) throw ApiError.forbidden("운영자만 할 수 있어요.");
    }
}
