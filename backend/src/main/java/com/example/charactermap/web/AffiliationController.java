package com.example.charactermap.web;

import com.example.charactermap.service.AccessGuard;
import com.example.charactermap.service.AffiliationService;
import com.example.charactermap.web.dto.AffiliationDto;
import com.example.charactermap.web.dto.Requests.Name;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** 관계도 단위 소속 */
@RestController
@RequestMapping("/api")
public class AffiliationController {
    private final AffiliationService affiliations;
    private final AccessGuard guard;

    public AffiliationController(AffiliationService affiliations, AccessGuard guard) {
        this.affiliations = affiliations;
        this.guard = guard;
    }

    @PostMapping("/maps/{mapId}/affiliations")
    public AffiliationDto add(@PathVariable Long mapId, @Valid @RequestBody Name body) {
        guard.edit(mapId);
        return affiliations.add(mapId, body.name());
    }

    @PatchMapping("/affiliations/{id}")
    public AffiliationDto rename(@PathVariable Long id, @Valid @RequestBody Name body) {
        guard.editAffiliation(id);
        return affiliations.rename(id, body.name());
    }

    @DeleteMapping("/affiliations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        guard.editAffiliation(id);
        affiliations.delete(id);
    }
}
