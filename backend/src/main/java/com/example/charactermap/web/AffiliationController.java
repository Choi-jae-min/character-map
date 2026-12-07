package com.example.charactermap.web;

import com.example.charactermap.service.AffiliationService;
import com.example.charactermap.web.dto.AffiliationDto;
import com.example.charactermap.web.dto.Requests.Name;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** 작품 단위 소속 */
@RestController
@RequestMapping("/api")
public class AffiliationController {
    private final AffiliationService affiliations;

    public AffiliationController(AffiliationService affiliations) {
        this.affiliations = affiliations;
    }

    @PostMapping("/works/{workId}/affiliations")
    public AffiliationDto add(@PathVariable Long workId, @Valid @RequestBody Name body) {
        return affiliations.add(workId, body.name());
    }

    @PatchMapping("/affiliations/{id}")
    public AffiliationDto rename(@PathVariable Long id, @Valid @RequestBody Name body) {
        return affiliations.rename(id, body.name());
    }

    @DeleteMapping("/affiliations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        affiliations.delete(id);
    }
}
