package com.example.charactermap.web.dto;

import java.util.List;

/**
 * 공개 열람 확인 창에 필요한 것만 (정책 8장): 작품 이름, 시점 이름과 회차.
 * 확인하기 전에는 이것만 받고 관계도 내용과 사진은 불러오지 않는다.
 * role: "owner" · "editor" · "viewer". 멤버면 확인 창을 띄우지 않는다.
 */
public record MapBrief(Long id, Long workId, String title, String role, List<SnapshotSummary> snapshots) {}
