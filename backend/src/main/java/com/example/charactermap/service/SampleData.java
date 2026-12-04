package com.example.charactermap.service;

import com.example.charactermap.domain.WorkRepository;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** DB가 비어 있을 때만 예시 작품 하나를 넣는다. 직접 지어낸 예시. */
@Configuration
public class SampleData {
    static final String TEXT = """
            이서하
            카엘 ↔ 이서하 : 계약 호위
            카엘 → 이서하 : 짝사랑
            이서하 ↔ 이도윤 : 남매
            마르센 공작 → 이서하 : 가문을 몰락시킨 원수
            이도윤 → 마르센 공작 : 배신
            백무현 → 이서하 : 스승
            백무현 ↔ 마르센 공작 : 숙적
            마르센 공작 → 레아 : 아버지
            레아 ↔ 이도윤 : 비밀 연인
            윤채린 ↔ 이서하 : 아카데미 친구
            한시온 → 카엘 : 옛 기사단 동료
            한시온 → 이서하 : 정보 거래
            """;

    @Bean
    ApplicationRunner seed(WorkRepository works, MapService service) {
        return args -> {
            if (works.count() == 0) {
                service.createWork("검은 탑의 서기관 (예시)", "1부 끝", TEXT.strip());
            }
        };
    }
}
