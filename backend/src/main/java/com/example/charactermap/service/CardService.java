package com.example.charactermap.service;

import com.example.charactermap.common.BadRequestException;
import com.example.charactermap.domain.Affiliation;
import com.example.charactermap.domain.CharacterCard;
import com.example.charactermap.domain.Snapshot;
import com.example.charactermap.repository.SnapshotRepository;
import com.example.charactermap.web.dto.CardDto;
import com.example.charactermap.web.dto.Requests.Position;
import com.example.charactermap.web.dto.Requests.UpdateCard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** 인물 카드: 설명·뱃지·소속·주요 인물 표시, 위치, 사진. */
@Service
@Transactional
public class CardService {
    private static final int MAX_PHOTO_BYTES = 2_000_000;

    private final SnapshotRepository snapshots;

    public CardService(SnapshotRepository snapshots) {
        this.snapshots = snapshots;
    }

    public record Photo(byte[] bytes, String type, int version) {}

    public CardDto update(Long snapshotId, UpdateCard body) {
        Snapshot s = snapshots.getOrThrow(snapshotId);
        s.touch();
        CharacterCard c = s.card(body.name().strip());
        c.setDescription(body.description());
        c.setBadges(body.badges());
        c.setMainOverride(body.main());
        if (body.affiliations() != null) {
            // 이 관계도의 소속만 붙인다
            Set<Long> valid = new HashSet<>();
            for (Affiliation a : s.getMap().getAffiliations()) valid.add(a.getId());
            c.setAffiliationIds(body.affiliations().stream().filter(valid::contains).distinct().toList());
        }
        return CardDto.of(c);
    }

    /** 인물을 지우면 그 인물이 나오는 관계도 함께 지운다. */
    public void delete(Long snapshotId, String name) {
        Snapshot s = snapshots.getOrThrow(snapshotId);
        s.touch();
        s.getRelations().removeIf(r -> r.getFromName().equals(name) || r.getToName().equals(name));
        s.getCards().removeIf(c -> c.getName().equals(name));
    }

    public void savePositions(Long snapshotId, List<Position> positions) {
        Snapshot s = snapshots.getOrThrow(snapshotId);
        s.touch();
        for (Position p : positions) s.card(p.name()).moveTo(p.x(), p.y());
    }

    public void clearPositions(Long snapshotId) {
        Snapshot s = snapshots.getOrThrow(snapshotId);
        s.touch();
        s.getCards().forEach(c -> c.moveTo(null, null));
    }

    public int savePhoto(Long snapshotId, String name, byte[] bytes, String type) {
        if (bytes == null || bytes.length == 0) throw new BadRequestException("이미지가 비어 있어요.");
        if (bytes.length > MAX_PHOTO_BYTES) throw new BadRequestException("이미지가 너무 커요 (2MB까지).");
        if (type == null || !type.startsWith("image/")) throw new BadRequestException("이미지 파일만 올릴 수 있어요.");
        Snapshot s = snapshots.getOrThrow(snapshotId);
        s.touch();
        CharacterCard c = s.card(name);
        c.setPhoto(bytes, type);
        return c.getPhotoVersion();
    }

    public void deletePhoto(Long snapshotId, String name) {
        Snapshot s = snapshots.getOrThrow(snapshotId);
        s.touch();
        s.findCard(name).ifPresent(c -> c.setPhoto(null, null));
    }

    @Transactional(readOnly = true)
    public Optional<Photo> photo(Long snapshotId, String name) {
        return snapshots.getOrThrow(snapshotId).findCard(name)
                .filter(c -> c.getPhoto() != null)
                .map(c -> new Photo(c.getPhoto(), c.getPhotoType(), c.getPhotoVersion()));
    }

    @Transactional(readOnly = true)
    public boolean isPublic(Long snapshotId) {
        return snapshots.getOrThrow(snapshotId).getMap().getVisibility() == com.example.charactermap.domain.Visibility.PUBLIC;
    }
}
