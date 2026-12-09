package com.example.charactermap.service;

import com.example.charactermap.repository.SnapshotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/** 인물 사진 읽기. 고치기는 OpService. */
@Service
@Transactional
public class CardService {
    private final SnapshotRepository snapshots;

    public CardService(SnapshotRepository snapshots) {
        this.snapshots = snapshots;
    }

    public record Photo(byte[] bytes, String type, int version) {}

    @Transactional(readOnly = true)
    public Optional<Photo> photo(Long snapshotId, String name) {
        // 시점의 카드를 통째로 읽지 않고 그 인물의 사진 칸만 읽는다 (Hibernate 바이트코드 보강이 없어 @Basic(LAZY)는 듣지 않는다).
        return snapshots.photoOf(snapshotId, name)
                .map(p -> new Photo(p.getPhoto(), p.getPhotoType(), p.getPhotoVersion()));
    }

    @Transactional(readOnly = true)
    public boolean isPublic(Long snapshotId) {
        return snapshots.getOrThrow(snapshotId).getMap().isOpen();
    }
}
