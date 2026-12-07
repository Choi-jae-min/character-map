package com.example.charactermap.web;

import com.example.charactermap.service.CardService;
import com.example.charactermap.web.dto.CardDto;
import com.example.charactermap.web.dto.Requests.Position;
import com.example.charactermap.web.dto.Requests.UpdateCard;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/** 한 시점의 인물 카드: 내용, 위치, 사진. 인물은 이름(?name=)으로 가리킨다. */
@RestController
@RequestMapping("/api/snapshots/{id}")
public class CardController {
    private final CardService cards;

    public CardController(CardService cards) {
        this.cards = cards;
    }

    @PutMapping("/cards")
    public CardDto update(@PathVariable Long id, @Valid @RequestBody UpdateCard body) {
        return cards.update(id, body);
    }

    @DeleteMapping("/cards")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @RequestParam String name) {
        cards.delete(id, name);
    }

    @PutMapping("/positions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void savePositions(@PathVariable Long id, @RequestBody List<@Valid Position> body) {
        cards.savePositions(id, body);
    }

    @DeleteMapping("/positions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearPositions(@PathVariable Long id) {
        cards.clearPositions(id);
    }

    @PutMapping("/photo")
    public Map<String, Integer> savePhoto(@PathVariable Long id, @RequestParam String name, @RequestBody byte[] body,
                                          @RequestHeader(HttpHeaders.CONTENT_TYPE) String type) {
        return Map.of("photoVersion", cards.savePhoto(id, name, body, type));
    }

    @DeleteMapping("/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePhoto(@PathVariable Long id, @RequestParam String name) {
        cards.deletePhoto(id, name);
    }

    /** 주소에 사진 버전(v)이 붙어 있어서 오래 캐시해도 된다. */
    @GetMapping("/photo")
    public ResponseEntity<byte[]> photo(@PathVariable Long id, @RequestParam String name) {
        return cards.photo(id, name)
                .map(p -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(p.type()))
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(30)))
                        .body(p.bytes()))
                .orElse(ResponseEntity.notFound().build());
    }
}
