package com.example.charactermap.config;

import com.example.charactermap.domain.Account;
import com.example.charactermap.repository.AccountRepository;
import com.example.charactermap.repository.WorkRepository;
import com.example.charactermap.service.AffiliationService;
import com.example.charactermap.service.CardService;
import com.example.charactermap.service.MapService;
import com.example.charactermap.service.RelationService;
import com.example.charactermap.service.WorkService;
import com.example.charactermap.web.dto.MapDetail;
import com.example.charactermap.web.dto.RelationDto;
import com.example.charactermap.web.dto.Requests.UpdateCard;
import com.example.charactermap.web.dto.WorkInfo;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.*;

/** DB가 비어 있을 때만 예시 작품과 관계도 하나를 넣는다. 직접 지어낸 예시. 작성자는 운영자 계정이고 비공개다 (정책 10장). */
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
    ApplicationRunner seed(WorkRepository works, AccountRepository accounts, WorkService workService, MapService mapService,
                          RelationService relationService, CardService cardService, AffiliationService affiliationService) {
        return args -> {
            if (works.count() > 0) return;
            Account admin = accounts.findFirstByRoleOrderByIdAsc(Account.Role.ADMIN).orElse(null);
            if (admin == null) return;
            WorkInfo w = workService.create("검은 탑의 서기관 (예시)", "판타지");
            MapDetail m = mapService.create(w.id(), admin.getId(), "1부 끝");
            Long snap = m.snapshots().get(0).id();
            List<RelationDto> rels = new ArrayList<>();
            for (String[] r : RELATIONS) {
                rels.add(new RelationDto(r[0], r[2], r[1], r[3], r[4], r[5].equals("star"), r[6]));
            }
            relationService.replaceAll(snap, rels);
            Map<String, Long> affIds = new HashMap<>();
            for (String[] c : CARDS) {
                List<Long> ids = new ArrayList<>();
                for (String a : c[1].split(",")) {
                    ids.add(affIds.computeIfAbsent(a, n -> affiliationService.add(m.id(), n).id()));
                }
                cardService.update(snap, new UpdateCard(c[0], c[3], c[2], null, ids));
            }
        };
    }
}
