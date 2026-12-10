package com.example.charactermap;

import com.example.charactermap.common.BadRequestException;
import com.example.charactermap.domain.Account;
import com.example.charactermap.repository.AccountRepository;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.repository.WorkRepository;
import com.example.charactermap.service.HomeService;
import com.example.charactermap.service.MapService;
import com.example.charactermap.service.WorkService;
import com.example.charactermap.web.dto.HomeDto;
import com.example.charactermap.web.dto.MapDetail;
import com.example.charactermap.web.dto.WorkInfo;
import com.example.charactermap.web.dto.WorkSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 홈 화면 API와 작품 장르·찾기 (정책 11장), 작품 하나에 관계도 여러 개 (정책 6장). */
@SpringBootTest
class HomeAndWorkTest {
    @Autowired WorkService workService;
    @Autowired MapService mapService;
    @Autowired HomeService homeService;
    @Autowired com.example.charactermap.repository.SnapshotRepository snapshots;
    @Autowired WorkRepository works;
    @Autowired MapRepository maps;
    @Autowired AccountRepository accounts;
    @Autowired org.springframework.transaction.support.TransactionTemplate tx;
    Account admin;

    @BeforeEach
    void clean() {
        maps.deleteAll(); // 예시 관계도도 지우고 빈 DB에서 시작
        works.deleteAll();
        admin = accounts.findFirstByRoleOrderByIdAsc(Account.Role.ADMIN).orElseThrow();
    }


    private com.example.charactermap.support.Fill fill() {
        return new com.example.charactermap.support.Fill(tx, snapshots);
    }

    private MapDetail newMap(String title, String genre, String snap) {
        WorkInfo w = workService.create(title, genre, admin.getId());
        return mapService.create(w.id(), admin.getId(), snap);
    }

    @Test
    void searchFindsByTitleAndPutsExactMatchFirst() {
        newMap("검은 탑의 서기관 2부", "판타지", "처음");
        newMap("검은 탑", null, "처음");
        newMap("달빛 정원", "로맨스", "처음");

        List<WorkSummary> hits = workService.list("검은 탑");
        assertThat(hits).extracting(WorkSummary::title).containsExactly("검은 탑", "검은 탑의 서기관 2부");
        assertThat(workService.list("  ")).hasSize(3);
        assertThat(workService.list("없는 작품")).isEmpty();
    }

    @Test
    void summaryCountsOnlyOpenMaps() {
        MapDetail m = newMap("달빛 정원", "  로맨스 ", "처음");
        WorkSummary s = workService.list(null).get(0);
        assertThat(s.genre()).isEqualTo("로맨스");
        assertThat(s.mapCount()).isZero(); // 비공개는 세지 않는다
        makePublic(m.id());
        assertThat(workService.list(null).get(0).mapCount()).isEqualTo(1);
        assertThat(m.genre()).isEqualTo("로맨스");
        assertThat(m.visibility()).isEqualTo("private");
        assertThat(m.owner()).isEqualTo(admin.getUsername());
    }

    /** 같은 작품에서 관계도를 또 만들면 같은 이름의 새 작품이 따로 생긴다 (작품 하나에 관계도 하나). */
    @Test
    void eachNewMapGetsItsOwnWork() {
        MapDetail a = newMap("달빛 정원", null, "처음");
        MapDetail b = mapService.create(a.workId(), admin.getId(), "100화 기준");
        assertThat(b.id()).isNotEqualTo(a.id());
        assertThat(b.workId()).isNotEqualTo(a.workId());
        makePublic(a.id());
        makePublic(b.id());
        assertThat(workService.list(null)).extracting(WorkSummary::title).containsExactly("달빛 정원", "달빛 정원");
        assertThat(workService.list(null)).extracting(WorkSummary::mapCount).containsExactly(1, 1);
    }

    @Test
    void blankTitleIsRejected() {
        assertThatThrownBy(() -> workService.create(" ", null, admin.getId())).isInstanceOf(BadRequestException.class);
    }

    @Test
    void homeCountsPeopleRelationsAndSortsByRecentEdit() throws InterruptedException {
        MapDetail a = newMap("작품 A", null, "1화");
        MapDetail b = newMap("작품 B", "무협", "1화");
        fill().relation(b.snapshots().get(0).id(), "갑", "을", "스승");
        Thread.sleep(5);
        fill().relation(a.snapshots().get(0).id(), "가", "나", "짝사랑");
        fill().relation(a.snapshots().get(0).id(), "나", "다", "원수");

        HomeDto home = homeService.home(admin.getId());
        assertThat(home.stats().works()).isEqualTo(2);
        assertThat(home.stats().people()).isEqualTo(5); // 가·나·다 + 갑·을
        assertThat(home.stats().relations()).isEqualTo(3);
        assertThat(home.maps()).extracting(HomeDto.MyMap::title).containsExactly("작품 A", "작품 B");
        HomeDto.MyMap first = home.maps().get(0);
        assertThat(first.mapId()).isEqualTo(a.id());
        assertThat(first.snapshotName()).isEqualTo("1화");
        assertThat(first.people()).isEqualTo(3);
        assertThat(first.visibility()).isEqualTo("private");
        assertThat(first.thumb().people()).hasSize(3); // 비공개여도 내 관계도에는 썸네일
        assertThat(first.thumb().lines()).hasSize(2);
    }

    @Test
    void workThumbIsNamelessShapeOfLatestOpenMap() throws InterruptedException {
        MapDetail old = newMap("달빛 정원", null, "처음");
        MapDetail fresh = mapService.create(old.workId(), admin.getId(), "100화");
        MapDetail secret = mapService.create(old.workId(), admin.getId(), "비공개");
        long oldSnap = old.snapshots().get(0).id(), freshSnap = fresh.snapshots().get(0).id();
        fill().relation(oldSnap, "가", "나", "짝사랑");
        assertThat(workService.list(null)).allMatch(w -> w.thumb() == null); // 공개 관계도가 없으면 없음

        makePublic(old.id());
        makePublic(fresh.id());
        fill().relation(freshSnap, "갑", "을", "스승");
        fill().relation(freshSnap, "갑", "병", "원수");
        tx.executeWithoutResult(st -> {
            var snap = snapshots.getOrThrow(freshSnap);
            snap.card("갑").moveTo(10.0, 20.0);
            snap.getRelations().get(0).set("갑", "을", "both", "스승", "blue", true, "secret");
        });
        Thread.sleep(5);
        tx.executeWithoutResult(st -> maps.getOrThrow(fresh.id()).touch());
        fill().relation(secret.snapshots().get(0).id(), "x", "y", "z"); // 비공개는 고르지 않는다
        tx.executeWithoutResult(st -> maps.getOrThrow(secret.id()).touch());

        // 관계도마다 작품이 따로라, 비공개 관계도의 작품에는 썸네일이 없다
        assertThat(workService.list(null)).filteredOn(w -> w.id().equals(secret.workId())).allMatch(w -> w.thumb() == null);
        com.example.charactermap.web.dto.MapThumb t = workService.list(null).stream()
                .filter(w -> w.id().equals(fresh.workId())).findFirst().orElseThrow().thumb();
        assertThat(t.people()).hasSize(3); // 갑·을·병 (가·나 관계도가 아님)
        assertThat(t.people().get(0)).isEqualTo(new com.example.charactermap.web.dto.MapThumb.Person(10.0, 20.0, false)); // 관계가 가장 많은 갑
        assertThat(t.lines()).containsExactly(
                new com.example.charactermap.web.dto.MapThumb.Line(0, 1, "both", "blue", true), // 별표라 색
                new com.example.charactermap.web.dto.MapThumb.Line(0, 2, "one", null, false));    // 별표 없으면 색 없음
    }

    @Test
    void workThumbKeepsAtMostEightMostConnectedPeople() {
        MapDetail m = newMap("인물 많은 작품", null, "처음");
        long snap = m.snapshots().get(0).id();
        for (int i = 1; i <= 10; i++) fill().relation(snap, "중심", "인물" + i, "동료");
        fill().relation(snap, "인물10", "인물9", "남매");
        makePublic(m.id());

        com.example.charactermap.web.dto.MapThumb t = workService.list(null).get(0).thumb();
        assertThat(t.people()).hasSize(com.example.charactermap.web.dto.MapThumb.MAX_PEOPLE);
        assertThat(t.people().get(0).main()).isTrue(); // 중심: 관계 10개
        assertThat(t.lines()).allSatisfy(e -> assertThat(e.a()).isLessThan(8).isNotEqualTo(e.b()));
        assertThat(t.lines()).hasSize(7 + 1); // 중심-인물 7개 + 인물10-인물9
    }

    private void makePublic(Long mapId) {
        tx.executeWithoutResult(st -> maps.getOrThrow(mapId).setVisibility(com.example.charactermap.domain.Visibility.PUBLIC));
    }
}
