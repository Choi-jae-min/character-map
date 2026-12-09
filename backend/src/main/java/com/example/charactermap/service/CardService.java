package com.example.charactermap.service;

import com.example.charactermap.repository.CardPhotos;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/** 인물 사진 읽기. 고치기는 OpService. */
@Service
@Transactional
public class CardService {
    private final CardPhotos photos;

    public CardService(CardPhotos photos) {
        this.photos = photos;
    }

    /** 사진 정보. 바이트는 bytes()로 따로 (304일 때는 읽지 않는다). */
    public record Photo(long cardId, String type, int version) {}

    // 시점의 카드를 읽지 않고 그 인물의 사진 칸만 읽는다 (카드 엔티티에는 photo 칸이 없다).
    @Transactional(readOnly = true)
    public Optional<Photo> photo(Long snapshotId, String name) {
        return photos.meta(snapshotId, name).map(p -> new Photo(p.cardId(), p.type(), p.version()));
    }

    @Transactional(readOnly = true)
    public Optional<byte[]> bytes(Photo photo) {
        return photos.bytes(photo.cardId());
    }
}
