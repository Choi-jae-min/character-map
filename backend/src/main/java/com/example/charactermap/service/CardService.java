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
        return snapshots.getOrThrow(snapshotId).findCard(name)
                .filter(c -> c.getPhoto() != null)
                .map(c -> new Photo(c.getPhoto(), c.getPhotoType(), c.getPhotoVersion()));
    }

    @Transactional(readOnly = true)
    public boolean isPublic(Long snapshotId) {
        return snapshots.getOrThrow(snapshotId).getMap().isOpen();
    }
}
