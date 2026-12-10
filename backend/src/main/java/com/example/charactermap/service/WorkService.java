package com.example.charactermap.service;

import com.example.charactermap.common.ApiError;
import com.example.charactermap.common.BadRequestException;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Snapshot;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.AccountRepository;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.repository.MemberRepository;
import com.example.charactermap.repository.WorkRepository;
import com.example.charactermap.security.CurrentUser;
import com.example.charactermap.security.Login;
import com.example.charactermap.web.dto.MapThumb;
import com.example.charactermap.web.dto.SnapshotSummary;
import com.example.charactermap.web.dto.WorkInfo;
import com.example.charactermap.web.dto.WorkPage;
import com.example.charactermap.web.dto.WorkPage.OpenMap;
import com.example.charactermap.web.dto.WorkSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 작품 정보: 만들기·찾기·조회·고치기 (정책 6장).
 * 작품은 만든 회원의 것이다. 이름·장르는 주인과 그 작품 관계도의 공동작업자만 고친다. 운영자는 고치지 않는다.
 */
@Service
@Transactional
public class WorkService {
    private final WorkRepository works;
    private final MapRepository maps;
    private final MemberRepository members;
    private final AccountRepository accounts;

    public WorkService(WorkRepository works, MapRepository maps, MemberRepository members, AccountRepository accounts) {
        this.works = works;
        this.maps = maps;
        this.members = members;
        this.accounts = accounts;
    }

    /** 주인이거나 이 작품 관계도의 공동작업자. 운영자는 어떤 경우에도 false. */
    @Transactional(readOnly = true)
    public boolean canEdit(Work w, Login login) {
        if (login == null || login.admin()) return false;
        return w.ownedBy(login.id()) || members.isCollaboratorOfWork(w.getId(), login.id());
    }

    /** 이름·장르 고치기. title이 null이면 그대로, genre가 null이면 그대로("")면 장르 없음). */
    public WorkInfo update(Long id, String title, String genre, Login login) {
        Work w = works.getOrThrow(id);
        if (login.admin()) throw ApiError.forbidden("운영자 계정은 작품 정보를 고칠 수 없어요.");
        if (!canEdit(w, login)) throw ApiError.forbidden("작품을 만든 사람과 공동작업자만 고칠 수 있어요.");
        if (title != null) {
            if (title.isBlank()) throw new BadRequestException("작품 이름을 비울 수 없어요.");
            w.setTitle(title.strip());
        }
        if (genre != null) w.setGenre(genre);
        return WorkInfo.of(w);
    }

    /** q가 있으면 제목에 q가 들어간 작품만 (대소문자 무시). 같은 제목이 먼저 온다. */
    @Transactional(readOnly = true)
    public List<WorkSummary> list(String q) {
        List<Work> found;
        if (q == null || q.isBlank()) {
            found = works.findAllByOrderByCreatedAtAsc();
        } else {
            String key = q.strip();
            found = works.findByTitleContainingIgnoreCaseOrderByCreatedAtAsc(key).stream()
                    .sorted((a, b) -> Boolean.compare(!a.getTitle().equalsIgnoreCase(key), !b.getTitle().equalsIgnoreCase(key)))
                    .toList();
        }
        return found.stream().map(this::summary).toList();
    }

    private WorkSummary summary(Work w) {
        List<RelMap> open = maps.findOpenByWork(w.getId());
        MapThumb thumb = open.stream()
                .max(Comparator.comparing(RelMap::getUpdatedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(RelMap::getId))
                .map(HomeService::recent)
                .map(MapThumb::of)
                .orElse(null);
        return new WorkSummary(w.getId(), w.getTitle(), w.getGenre(), open.size(), thumb);
    }

    /** 작품 페이지: 전체 공개 관계도를 회차 순으로 (회차가 없는 관계도는 맨 뒤). 비회원도 본다. */
    @Transactional(readOnly = true)
    public WorkPage page(Long id) {
        Work w = works.getOrThrow(id);
        List<OpenMap> list = maps.findOpenByWork(id).stream()
                .map(m -> new OpenMap(m.getId(), topEpisode(m), m.getSnapshots().stream().map(SnapshotSummary::of).toList()))
                .sorted(Comparator.comparing(OpenMap::episode, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(OpenMap::mapId))
                .toList();
        return new WorkPage(WorkInfo.of(w), list, canEdit(w, CurrentUser.get().orElse(null)));
    }

    private static Integer topEpisode(RelMap m) {
        return m.getSnapshots().stream().map(Snapshot::getEpisode).filter(Objects::nonNull)
                .max(Integer::compare).orElse(null);
    }

    /** 새 작품. 만든 회원(ownerId)이 주인이다. */
    public WorkInfo create(String title, String genre, Long ownerId) {
        if (title == null || title.isBlank()) throw new BadRequestException("작품 이름을 비울 수 없어요.");
        Work w = new Work(title.strip(), accounts.findById(ownerId).orElseThrow());
        w.setGenre(genre);
        return WorkInfo.of(works.save(w));
    }

    @Transactional(readOnly = true)
    public WorkInfo get(Long id) {
        return WorkInfo.of(works.getOrThrow(id));
    }
}
