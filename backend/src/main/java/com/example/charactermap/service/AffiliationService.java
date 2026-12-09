package com.example.charactermap.service;

import com.example.charactermap.common.BadRequestException;
import com.example.charactermap.domain.Affiliation;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.repository.AffiliationRepository;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.web.dto.AffiliationDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관계도 단위 소속 목록. 이름을 바꾸거나 지우면 모든 시점에 반영된다. */
@Service
@Transactional
public class AffiliationService {
    private final MapRepository maps;
    private final AffiliationRepository affiliations;

    public AffiliationService(MapRepository maps, AffiliationRepository affiliations) {
        this.maps = maps;
        this.affiliations = affiliations;
    }

    /** 같은 이름(앞뒤 공백 무시)이 이미 있으면 새로 만들지 않고 그걸 돌려준다. */
    public AffiliationDto add(Long mapId, String name) {
        RelMap m = maps.getOrThrow(mapId);
        String n = name.strip();
        Affiliation a = m.getAffiliations().stream().filter(x -> x.getName().equals(n)).findFirst()
                .orElseGet(() -> m.addAffiliation(n));
        m.touch();
        maps.flush();
        return AffiliationDto.of(a);
    }

    public AffiliationDto rename(Long id, String name) {
        Affiliation a = affiliations.getOrThrow(id);
        String n = name.strip();
        boolean taken = a.getMap().getAffiliations().stream().anyMatch(x -> x != a && x.getName().equals(n));
        if (taken) throw new BadRequestException("이미 있는 소속 이름이에요: " + n);
        a.setName(n);
        a.getMap().touch();
        return AffiliationDto.of(a);
    }

    /** 지우면 이 관계도 모든 시점의 인물 카드에서도 빠진다. */
    public void delete(Long id) {
        Affiliation a = affiliations.getOrThrow(id);
        a.getMap().removeAffiliation(a);
        a.getMap().touch();
    }
}
