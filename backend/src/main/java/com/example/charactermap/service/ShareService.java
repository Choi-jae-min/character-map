package com.example.charactermap.service;

import com.example.charactermap.common.ApiError;
import com.example.charactermap.common.BadRequestException;
import com.example.charactermap.common.NotFoundException;
import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.Invite;
import com.example.charactermap.domain.Invite.Status;
import com.example.charactermap.domain.MapMember;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Visibility;
import com.example.charactermap.mail.Outbox;
import com.example.charactermap.repository.AccountRepository;
import com.example.charactermap.repository.InviteRepository;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.repository.MemberRepository;
import com.example.charactermap.security.RateLimiter;
import com.example.charactermap.share.AccessChanged;
import com.example.charactermap.web.dto.ShareDtos.InviteCard;
import com.example.charactermap.web.dto.ShareDtos.Members;
import com.example.charactermap.web.dto.ShareDtos.Pending;
import com.example.charactermap.web.dto.ShareDtos.Person;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * 공동 편집과 공개 범위 (정책 5장).
 * - 정원은 작성자 포함 3명(공동작업자 2자리). 대기 중인 초대는 세지 않는다.
 * - 수락은 관계도 행을 잠그고(FOR UPDATE) 빈자리를 고른다. (map_id, seat) 유일 제약이 한 번 더 막는다.
 */
@Service
@Transactional
public class ShareService {
    /** 작성자 포함 정원 */
    public static final int MAX = 3;
    private static final int SEATS = MAX - 1;

    private final MapRepository maps;
    private final MemberRepository members;
    private final InviteRepository invites;
    private final AccountRepository accounts;
    private final AccessGuard guard;
    private final Outbox outbox;
    private final RateLimiter limiter;
    private final ApplicationEventPublisher events;

    public ShareService(MapRepository maps, MemberRepository members, InviteRepository invites, AccountRepository accounts,
                        AccessGuard guard, Outbox outbox, RateLimiter limiter, ApplicationEventPublisher events) {
        this.maps = maps;
        this.members = members;
        this.invites = invites;
        this.accounts = accounts;
        this.guard = guard;
        this.outbox = outbox;
        this.limiter = limiter;
        this.events = events;
    }

    // ---- 멤버 ----

    /** 멤버만 본다. 대기 중인 초대는 작성자에게만 보인다. */
    @Transactional(readOnly = true)
    public Members members(Long mapId, Long userId) {
        AccessGuard.Role role = guard.edit(mapId);
        RelMap m = maps.getOrThrow(mapId);
        List<Person> editors = members.findByMapIdOrderByJoinedAtAsc(mapId).stream()
                .map(x -> new Person(x.getAccount().getId(), x.getAccount().getUsername())).toList();
        List<Pending> pending = role != AccessGuard.Role.OWNER ? List.of() : waiting(mapId).stream()
                .map(i -> new Pending(i.getId(), i.getInvitee().getUsername(), i.getExpiresAt())).toList();
        return new Members(new Person(m.getOwner().getId(), m.getOwner().getUsername()), editors, pending, MAX);
    }

    /** 작성자가 내보내거나(owner) 공동작업자가 스스로 나간다(본인). */
    public void remove(Long mapId, Long accountId, Long userId) {
        boolean self = accountId.equals(userId);
        if (self) guard.edit(mapId);
        else guard.own(mapId);
        MapMember mm = members.findByMapIdAndAccountId(mapId, accountId)
                .orElseThrow(() -> new NotFoundException("이 관계도의 공동작업자가 아니에요."));
        members.delete(mm);
        maps.getOrThrow(mapId).touch();
        events.publishEvent(AccessChanged.member(mapId, accountId));
    }

    // ---- 초대 ----

    /** 작성자가 이메일 인증을 마친 회원을 이메일로 초대한다. 그 주소의 회원이 없으면 알려 준다. */
    public Pending invite(Long mapId, String rawEmail, Long userId) {
        guard.own(mapId);
        limiter.check(RateLimiter.Rule.INVITE_USER, String.valueOf(userId));
        String email = rawEmail == null ? "" : rawEmail.strip().toLowerCase(Locale.ROOT);
        if (email.isEmpty()) throw new BadRequestException("초대할 사람의 이메일을 적어 주세요.");
        Account who = accounts.findByEmail(email).filter(Account::isVerified)
                .orElseThrow(() -> new ApiError(HttpStatus.NOT_FOUND, "NO_MEMBER",
                        "그 이메일로 가입한 회원이 없어요. 가입하고 이메일 인증을 마친 회원만 초대할 수 있어요."));
        if (who.isAdmin()) throw ApiError.forbidden("운영자 계정은 공동작업자로 초대할 수 없어요. 운영자는 읽기만 해요.");
        RelMap m = maps.getOrThrow(mapId);
        if (who.getId().equals(m.getOwner().getId()) || members.existsByMapIdAndAccountId(mapId, who.getId())) {
            throw ApiError.conflict("ALREADY_MEMBER", "이미 이 관계도의 멤버예요.");
        }
        if (members.countByMapId(mapId) >= SEATS) throw full();
        LocalDateTime now = LocalDateTime.now();
        for (Invite old : invites.findByMapIdAndInviteeIdAndStatus(mapId, who.getId(), Status.PENDING)) {
            if (old.waiting(now)) throw ApiError.conflict("ALREADY_INVITED", "이미 초대했어요. 답을 기다리는 중이에요.");
            old.close(Status.CANCELED); // 만료된 초대는 닫고 새로 보낸다
        }
        Invite i = invites.save(new Invite(m, who));
        outbox.send(who.getEmail(), "공동 편집 초대",
                m.getOwner().getUsername() + "님이 \"" + m.getWork().getTitle() + "\" 관계도를 함께 고치자고 초대했어요.\n\n"
                        + "아래 링크에서 7일 안에 수락하거나 거절할 수 있어요.\n" + outbox.link("/invites/" + i.getId())
                        + "\n\n모르는 초대라면 거절하거나 무시해 주세요.");
        return new Pending(i.getId(), who.getUsername(), i.getExpiresAt());
    }

    /** 작성자가 대기 중인 초대를 취소한다. */
    public void cancel(Long inviteId) {
        Invite i = invites.getOrThrow(inviteId);
        guard.own(i.getMap().getId());
        if (i.getStatus() != Status.PENDING) throw ApiError.conflict("INVITE_CLOSED", "이미 끝난 초대예요.");
        i.close(Status.CANCELED);
    }

    /** 받은 초대 (대기 중, 만료 전). */
    @Transactional(readOnly = true)
    public List<InviteCard> received(Long userId) {
        LocalDateTime now = LocalDateTime.now();
        return invites.findByInviteeIdAndStatusOrderByCreatedAtDesc(userId, Status.PENDING).stream()
                .filter(i -> i.waiting(now)).map(ShareService::card).toList();
    }

    /** 초대 한 장: 받은 사람만 본다 (다른 사람에게는 404). */
    @Transactional(readOnly = true)
    public InviteCard get(Long inviteId, Long userId) {
        return card(mine(inviteId, userId));
    }

    /**
     * 수락. 관계도 행을 잠근 뒤 빈자리를 골라 참여한다. 정원이 찼으면 409 FULL.
     * 동시에 여러 명이 수락해도 잠금 순서대로 처리되고, 잠금을 빠져나가더라도 자리 유일 제약에 걸린다.
     */
    public InviteCard accept(Long inviteId, Long userId) {
        Invite i = mine(inviteId, userId);
        if (i.getInvitee().isAdmin()) throw ApiError.forbidden("운영자 계정은 초대를 받을 수 없어요. 운영자는 읽기만 해요.");
        RelMap m = maps.lockById(i.getMap().getId()).orElseThrow(() -> new NotFoundException("관계도가 없어요."));
        if (members.existsByMapIdAndAccountId(m.getId(), userId)) { // 두 번 눌러도 한 번만
            if (i.getStatus() == Status.PENDING) i.close(Status.ACCEPTED);
            return card(i);
        }
        open(i);
        List<Short> taken = members.seatsOf(m.getId());
        int seat = 1;
        while (taken.contains((short) seat)) seat++;
        if (seat > SEATS) throw full();
        try {
            members.saveAndFlush(new MapMember(m, i.getInvitee(), seat));
        } catch (DataIntegrityViolationException e) {
            throw full();
        }
        i.close(Status.ACCEPTED);
        m.touch();
        return card(i);
    }

    public void decline(Long inviteId, Long userId) {
        Invite i = mine(inviteId, userId);
        open(i);
        i.close(Status.DECLINED);
    }

    // ---- 공개 범위·지우기 ----

    /**
     * 작성자만. 신고로 내려간 관계도는 다시 공개할 수 없다 (운영자가 풀어야 함, 정책 9장).
     * 비공개로 바꾸면 멤버가 아닌 사람은 바로 볼 수 없다.
     */
    public Visibility visibility(Long mapId, String value) {
        guard.own(mapId);
        Visibility v;
        try {
            v = Visibility.valueOf(value == null ? "" : value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("공개 범위는 private 또는 public이에요.");
        }
        RelMap m = maps.getOrThrow(mapId);
        if (v == Visibility.PUBLIC && m.isHidden()) {
            throw ApiError.conflict("HIDDEN", "신고로 공개가 멈춘 관계도예요. 운영자가 풀어 줘야 다시 공개할 수 있어요.");
        }
        if (m.getVisibility() != v) {
            m.setVisibility(v);
            m.touch();
            if (v == Visibility.PRIVATE) events.publishEvent(AccessChanged.outsiders(mapId));
        }
        return v;
    }

    /** 작성자만. 시점·카드·사진·소속·멤버·초대가 함께 지워진다. */
    public void delete(Long mapId) {
        guard.own(mapId);
        maps.delete(maps.getOrThrow(mapId));
        events.publishEvent(AccessChanged.gone(mapId));
    }

    // ---- 도우미 ----

    private List<Invite> waiting(Long mapId) {
        LocalDateTime now = LocalDateTime.now();
        return invites.findByMapIdAndStatusOrderByCreatedAtAsc(mapId, Status.PENDING).stream().filter(i -> i.waiting(now)).toList();
    }

    private Invite mine(Long inviteId, Long userId) {
        Invite i = invites.getOrThrow(inviteId);
        if (!i.getInvitee().getId().equals(userId)) throw new NotFoundException("초대가 없어요: " + inviteId);
        return i;
    }

    private static void open(Invite i) {
        if (i.getStatus() != Status.PENDING) throw new ApiError(HttpStatus.GONE, "INVITE_CLOSED", "취소되었거나 이미 답한 초대예요.");
        if (!i.waiting(LocalDateTime.now())) throw new ApiError(HttpStatus.GONE, "INVITE_EXPIRED", "초대가 만료됐어요 (7일). 작성자에게 다시 초대해 달라고 해 주세요.");
    }

    private static ApiError full() {
        return ApiError.conflict("FULL", "정원이 찼어요. 한 관계도는 작성자 포함 " + MAX + "명까지 함께 고칠 수 있어요.");
    }

    private static InviteCard card(Invite i) {
        RelMap m = i.getMap();
        return new InviteCard(i.getId(), m.getId(), m.getWork().getTitle(), m.getOwner().getUsername(),
                i.getStatus().name().toLowerCase(), i.getExpiresAt());
    }
}
