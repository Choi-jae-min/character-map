package com.example.charactermap.share;

/**
 * 관계도를 볼 수 있는 사람이 바뀜 (정책 5장 "연결을 바로 끊어요").
 * accountId가 있으면 그 사람만, null이면 그 관계도의 멤버가 아닌 모든 사람. deleted면 관계도가 지워짐.
 * 실시간 편집(5단계)이 DB 저장이 끝난 뒤 받아서 연결을 끊는다.
 */
public record AccessChanged(long mapId, Long accountId, boolean deleted) {
    public static AccessChanged member(long mapId, long accountId) { return new AccessChanged(mapId, accountId, false); }
    public static AccessChanged outsiders(long mapId) { return new AccessChanged(mapId, null, false); }
    public static AccessChanged gone(long mapId) { return new AccessChanged(mapId, null, true); }
}
