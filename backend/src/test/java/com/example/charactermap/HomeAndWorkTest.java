package com.example.charactermap;

import com.example.charactermap.common.BadRequestException;
import com.example.charactermap.domain.Account;
import com.example.charactermap.repository.AccountRepository;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.repository.WorkRepository;
import com.example.charactermap.service.HomeService;
import com.example.charactermap.service.MapService;
import com.example.charactermap.service.RelationService;
import com.example.charactermap.service.WorkService;
import com.example.charactermap.web.dto.HomeDto;
import com.example.charactermap.web.dto.MapDetail;
import com.example.charactermap.web.dto.RelationDto;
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
    @Autowired RelationService relationService;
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

    private static RelationDto rel(String a, String b, String label) {
        return new RelationDto(a, b, "one", label, "blue", false, "open");
    }

    private MapDetail newMap(String title, String genre, String snap) {
        WorkInfo w = workService.create(title, genre);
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

    @Test
    void oneWorkCanHaveManyMaps() {
        MapDetail a = newMap("달빛 정원", null, "처음");
        MapDetail b = mapService.create(a.workId(), admin.getId(), "100화 기준");
        assertThat(b.id()).isNotEqualTo(a.id());
        makePublic(a.id());
        makePublic(b.id());
        assertThat(workService.list(null).get(0).mapCount()).isEqualTo(2);
    }

    @Test
    void updateChangesOnlySentFields() {
        WorkInfo w = workService.create("달빛 정원", "로맨스");
        assertThat(workService.update(w.id(), null, "판타지").title()).isEqualTo("달빛 정원");
        assertThat(workService.update(w.id(), "달빛 정원의 계약", null).genre()).isEqualTo("판타지");
        assertThat(workService.update(w.id(), null, "").genre()).isNull();
        assertThatThrownBy(() -> workService.update(w.id(), " ", null)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void homeCountsPeopleRelationsAndSortsByRecentEdit() throws InterruptedException {
        MapDetail a = newMap("작품 A", null, "1화");
        MapDetail b = newMap("작품 B", "무협", "1화");
        relationService.replaceAll(b.snapshots().get(0).id(), List.of(rel("갑", "을", "스승")));
        Thread.sleep(5);
        relationService.replaceAll(a.snapshots().get(0).id(), List.of(rel("가", "나", "짝사랑"), rel("나", "다", "원수")));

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
    }

    private void makePublic(Long mapId) {
        tx.executeWithoutResult(st -> maps.getOrThrow(mapId).setVisibility(com.example.charactermap.domain.Visibility.PUBLIC));
    }
}
