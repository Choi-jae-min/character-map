package com.example.charactermap.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 인물 사진 바이트(character_card.photo)만 따로 읽고 쓴다.
 * 카드 엔티티에는 photo 칸이 없어서, 카드·시점을 읽는 모든 경로(시점 상세, 홈, 작품 목록, 연산 적용 …)는
 * 사진 bytea를 select하지 않는다. 사진은 GET /api/snapshots/{id}/photo 한 장씩만 이 클래스로 읽는다.
 * JPA 트랜잭션 안에서 부르면 같은 연결을 쓴다 (JpaTransactionManager가 JDBC 연결을 공유한다).
 */
@Repository
public class CardPhotos {
    private final JdbcTemplate jdbc;

    public CardPhotos(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Meta(long cardId, String type, int version) {}

    /** 그 시점·그 인물의 사진 정보(바이트 없이). ETag 비교(304)는 이것만으로 한다. */
    public Optional<Meta> meta(long snapshotId, String name) {
        return jdbc.query("select id, photo_type, photo_version from character_card"
                        + " where snapshot_id = ? and name = ? and photo_type is not null",
                (rs, i) -> new Meta(rs.getLong(1), rs.getString(2), rs.getInt(3)), snapshotId, name)
                .stream().findFirst();
    }

    /** 카드 한 장의 사진 바이트. 다른 카드는 읽지 않는다. */
    public Optional<byte[]> bytes(long cardId) {
        return jdbc.query("select photo from character_card where id = ? and photo is not null",
                (rs, i) -> rs.getBytes(1), cardId).stream().findFirst();
    }

    /** 바이트만 바꾼다 (null이면 지운다). 메타데이터는 CharacterCard.setPhotoMeta. */
    public void write(long cardId, byte[] bytes) {
        jdbc.update("update character_card set photo = ? where id = ?", bytes, cardId);
    }

    /** 시점을 복사할 때: from 시점의 같은 이름 카드 사진을 to 시점 카드로 DB 안에서 복사한다 (앱 메모리로 꺼내지 않는다). */
    public void copy(long fromSnapshotId, long toSnapshotId) {
        jdbc.update("update character_card set photo = (select f.photo from character_card f"
                + " where f.snapshot_id = ? and f.name = character_card.name)"
                + " where snapshot_id = ? and photo_type is not null", fromSnapshotId, toSnapshotId);
    }
}
