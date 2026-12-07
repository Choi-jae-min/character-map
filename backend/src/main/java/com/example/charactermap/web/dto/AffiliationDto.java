package com.example.charactermap.web.dto;

import com.example.charactermap.domain.Affiliation;

public record AffiliationDto(Long id, String name) {
    public static AffiliationDto of(Affiliation a) {
        return new AffiliationDto(a.getId(), a.getName());
    }
}
