package com.example.charactermap.config;

import com.example.charactermap.domain.Account;
import com.example.charactermap.repository.AccountRepository;
import com.example.charactermap.repository.WorkRepository;
import com.example.charactermap.service.MapService;
import com.example.charactermap.service.OpService;
import com.example.charactermap.service.SnapshotService;
import com.example.charactermap.service.WorkService;
import com.example.charactermap.web.dto.MapDetail;
import com.example.charactermap.web.dto.Op;
import com.example.charactermap.web.dto.WorkInfo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

import java.util.*;

/**
 * DB가 비어 있을 때만 예시 작품과 관계도 하나를 넣는다. 직접 지어낸 예시. 작성자는 운영자 계정이고 비공개다 (정책 10장).
 * 내 컴퓨터(local)에서만 켠다 (app.sample-data=true). dev·운영은 끈다: 관계도를 모두 지운 뒤 다시 켜져도 예시가 되살아나지 않게.
 */
@Configuration
public class SampleData {
    // 인물 A, 방향, 인물 B, 관계, 색, 주요 관계, 상태
    static final String[][] RELATIONS = {
            {"카엘", "both", "이서하", "계약 호위", "blue", "", "open"},
            {"카엘", "one", "이서하", "짝사랑", "pink", "star", "open"},
            {"이서하", "both", "이도윤", "남매", "yellow", "", "open"},
            {"마르센 공작", "one", "이서하", "가문을 몰락시킨 원수", "red", "star", "open"},
            {"이도윤", "one", "마르센 공작", "배신", "purple", "star", "open"},
            {"백무현", "one", "이서하", "스승", "teal", "", "ended"},
            {"백무현", "both", "마르센 공작", "숙적", "red", "", "open"},
            {"마르센 공작", "one", "레아", "아버지", "yellow", "", "open"},
            {"레아", "both", "이도윤", "비밀 연인", "pink", "star", "secret"},
            {"윤채린", "both", "이서하", "아카데미 친구", "green", "", "open"},
            {"한시온", "one", "카엘", "옛 기사단 동료", "purple", "", "ended"},
            {"한시온", "one", "이서하", "정보 거래", "orange", "", "open"},
    };

    // 인물, 소속(쉼표), 뱃지, 설명
    static final String[][] CARDS = {
            {"이서하", "아카데미", "주인공", "몰락한 가문의 영애. 아카데미에서 서기관이 되려 한다."},
            {"카엘", "기사단", "기사", "서하와 계약한 호위 기사."},
            {"이도윤", "공작가", "", "서하의 오빠. 공작가에 몸을 의탁했다."},
            {"마르센 공작", "공작가", "흑막", "서하 가문을 몰락시킨 장본인."},
            {"레아", "공작가,아카데미", "", "마르센 공작의 딸."},
            {"백무현", "흑검문", "사망", "서하의 검술 스승. 1부 끝에서 사망."},
            {"윤채린", "아카데미", "", "아카데미 친구."},
            {"한시온", "기사단", "", "정보상."},
    };

    @Bean
    ApplicationRunner seed(@Value("${app.sample-data:false}") boolean enabled, WorkRepository works, AccountRepository accounts, WorkService workService, MapService mapService,
                          OpService ops, SnapshotService snapshots, JsonMapper json) {
        return args -> {
            if (!enabled || works.count() > 0) return;
            Account admin = accounts.findFirstByRoleOrderByIdAsc(Account.Role.ADMIN).orElse(null);
            if (admin == null) return;
            WorkInfo w = workService.create("검은 탑의 서기관 (예시)", "판타지", admin.getId());
            MapDetail m = mapService.create(w.id(), admin.getId(), "1부 끝");
            Long snap = m.snapshots().get(0).id();
            int[] n = {0};
            // 연산 하나 적용하고 결과 data를 돌려준다
            java.util.function.Function<Map<String, Object>, Map<?, ?>> run = fields -> {
                Map<String, Object> f = new HashMap<>(fields);
                f.put("clientOpId", "seed-" + (++n[0]));
                String out = ops.applyAs(m.id(), admin.getId(), admin.getUsername(), json.convertValue(f, Op.class));
                return (Map<?, ?>) json.readValue(out, Map.class).get("data");
            };
            for (String[] r : RELATIONS) {
                run.apply(Map.of("type", "relation.add", "snapshotId", snap, "a", r[0], "b", r[2], "kind", r[1],
                        "label", r[3], "color", r[4], "starred", r[5].equals("star"), "status", r[6]));
            }
            Map<String, Long> affIds = new HashMap<>();
            Map<String, Long> cardIds = new HashMap<>();
            for (var c : snapshots.get(snap).cards()) cardIds.put(c.name(), c.id());
            for (String[] c : CARDS) {
                List<Long> ids = new ArrayList<>();
                for (String a : c[1].split(",")) {
                    ids.add(affIds.computeIfAbsent(a, x ->
                            ((Number) run.apply(Map.of("type", "affiliation.add", "name", x)).get("id")).longValue()));
                }
                run.apply(Map.of("type", "card.update", "id", cardIds.get(c[0]), "rev", 1L,
                        "description", c[3], "badges", c[2], "affiliations", ids));
            }
        };
    }
}
