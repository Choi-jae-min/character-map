package com.example.charactermap.web;

import com.example.charactermap.service.AccessGuard;
import com.example.charactermap.service.CardService;
import com.example.charactermap.web.dto.CardDto;
import com.example.charactermap.web.dto.Requests.Position;
import com.example.charactermap.web.dto.Requests.UpdateCard;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/** 한 시점의 인물 카드: 내용, 위치, 사진. 인물은 이름(?name=)으로 가리킨다. */
@RestController
@RequestMapping("/api/snapshots/{id}")
public class CardController {
    private final CardService cards;
    private final AccessGuard guard;

    public CardController(CardService cards, AccessGuard guard) {
        this.cards = cards;
        this.guard = guard;
    }

    @PutMapping("/cards")
    public CardDto update(@PathVariable Long id, @Valid @RequestBody UpdateCard body) {
        guard.editSnapshot(id);
        return cards.update(id, body);
    }

    @DeleteMapping("/cards")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @RequestParam String name) {
        guard.editSnapshot(id);
        cards.delete(id, name);
    }

    @PutMapping("/positions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void savePositions(@PathVariable Long id, @RequestBody List<@Valid Position> body) {
        guard.editSnapshot(id);
        cards.savePositions(id, body);
    }

    @DeleteMapping("/positions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearPositions(@PathVariable Long id) {
        guard.editSnapshot(id);
        cards.clearPositions(id);
    }

    @PutMapping("/photo")
    public Map<String, Integer> savePhoto(@PathVariable Long id, @RequestParam String name, @RequestBody byte[] body,
                                          @RequestHeader(HttpHeaders.CONTENT_TYPE) String type) {
        guard.editSnapshot(id);
        return Map.of("photoVersion", cards.savePhoto(id, name, body, type));
    }

    @DeleteMapping("/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePhoto(@PathVariable Long id, @RequestParam String name) {
        guard.editSnapshot(id);
        cards.deletePhoto(id, name);
    }

    /**
     * 사진은 그 관계도를 볼 수 있는 사람에게 보인다 (정책 2장).
     * 공개 관계도는 public 1분 캐시, 비공개는 private no-cache로 볼 때마다 권한을 다시 확인한다 (바뀌지 않았으면 304).
     */
    @GetMapping("/photo")
    public ResponseEntity<byte[]> photo(@PathVariable Long id, @RequestParam String name, WebRequest request) {
        AccessGuard.Role role = guard.readSnapshot(id);
        CacheControl cache = role == AccessGuard.Role.VIEWER || cards.isPublic(id)
                ? CacheControl.maxAge(Duration.ofSeconds(60)).cachePublic()
                : CacheControl.noCache().cachePrivate();
        var photo = cards.photo(id, name).orElse(null);
        if (photo == null) return ResponseEntity.notFound().cacheControl(cache).build();
        String etag = "\"p" + id + "-" + photo.version() + "\"";
        if (request.checkNotModified(etag)) return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(etag).cacheControl(cache).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.type()))
                .cacheControl(cache)
                .eTag(etag)
                .body(photo.bytes());
    }
}
