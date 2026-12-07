package com.example.charactermap.service;

import com.example.charactermap.common.BadRequestException;
import com.example.charactermap.domain.Affiliation;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.AffiliationRepository;
import com.example.charactermap.repository.WorkRepository;
import com.example.charactermap.web.dto.AffiliationDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 작품 단위 소속 목록. 이름을 바꾸거나 지우면 모든 시점에 반영된다. */
@Service
@Transactional
public class AffiliationService {
    private final WorkRepository works;
    private final AffiliationRepository affiliations;

    public AffiliationService(WorkRepository works, AffiliationRepository affiliations) {
        this.works = works;
        this.affiliations = affiliations;
    }

    /** 같은 이름(앞뒤 공백 무시)이 이미 있으면 새로 만들지 않고 그걸 돌려준다. */
    public AffiliationDto add(Long workId, String name) {
        Work w = works.getOrThrow(workId);
        String n = name.strip();
        Affiliation a = w.getAffiliations().stream().filter(x -> x.getName().equals(n)).findFirst()
                .orElseGet(() -> w.addAffiliation(n));
        works.flush();
        return AffiliationDto.of(a);
    }

    public AffiliationDto rename(Long id, String name) {
        Affiliation a = affiliations.getOrThrow(id);
        String n = name.strip();
        boolean taken = a.getWork().getAffiliations().stream().anyMatch(x -> x != a && x.getName().equals(n));
        if (taken) throw new BadRequestException("이미 있는 소속 이름이에요: " + n);
        a.setName(n);
        return AffiliationDto.of(a);
    }

    /** 지우면 이 작품 모든 시점의 인물 카드에서도 빠진다. */
    public void delete(Long id) {
        Affiliation a = affiliations.getOrThrow(id);
        a.getWork().removeAffiliation(a);
    }
}
