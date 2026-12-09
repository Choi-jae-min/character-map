package com.example.charactermap.web;

import com.example.charactermap.security.CurrentUser;
import com.example.charactermap.security.Login;
import com.example.charactermap.service.AccessGuard;
import com.example.charactermap.service.CardService;
import com.example.charactermap.service.OpService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;

import java.util.Map;

/** 인물 사진 (바이너리). 인물은 이름(?name=)으로 가리킨다. 다른 고치기는 OpController. */
@RestController
@RequestMapping("/api/snapshots/{id}")
public class CardController {
    private final CardService cards;
    private final OpService ops;
    private final AccessGuard guard;

    public CardController(CardService cards, OpService ops, AccessGuard guard) {
        this.cards = cards;
        this.ops = ops;
        this.guard = guard;
    }

    /** 사진 올리기. 연산 기록(photo.set)과 알림은 다른 고치기와 같다. */
    @PutMapping("/photo")
    public Map<String, Integer> savePhoto(@PathVariable Long id, @RequestParam String name, @RequestBody byte[] body,
                                          @RequestHeader(HttpHeaders.CONTENT_TYPE) String type) {
        Login me = CurrentUser.require();
        return Map.of("photoVersion", ops.photo(id, name, body, type, me.id(), me.username()));
    }

    @DeleteMapping("/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePhoto(@PathVariable Long id, @RequestParam String name) {
        Login me = CurrentUser.require();
        ops.photo(id, name, null, null, me.id(), me.username());
    }

    /**
     * 사진은 그 관계도를 볼 수 있는 사람에게 보인다 (정책 2장).
     * 공개·비공개 모두 private, no-cache: 공유 캐시(프록시·CDN)에는 남지 않고, 브라우저는 쓸 때마다 서버에 다시 묻는다.
     * 권한 확인(guard)을 먼저 하고 그 뒤에만 ETag를 비교한다. 그래서 공개를 거둔 뒤에는 같은 ETag를 들고 와도 비멤버는 404,
     * 멤버는 바뀌지 않았으면 304다. no-store가 아니라 no-cache인 이유: 사진은 최대 2MB라 멤버가 볼 때마다 다시 받지 않게 한다.
     */
    @GetMapping("/photo")
    public ResponseEntity<byte[]> photo(@PathVariable Long id, @RequestParam String name, WebRequest request) {
        guard.readSnapshot(id);
        CacheControl cache = CacheControl.noCache().cachePrivate();
        var photo = cards.photo(id, name).orElse(null);
        if (photo == null) return ResponseEntity.notFound().cacheControl(cache).build();
        String etag = "\"p" + id + "-" + photo.cardId() + "-" + photo.version() + "\"";
        if (request.checkNotModified(etag)) return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(etag).cacheControl(cache).build();
        byte[] bytes = cards.bytes(photo).orElse(null);
        if (bytes == null) return ResponseEntity.notFound().cacheControl(cache).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.type()))
                .cacheControl(cache)
                .eTag(etag)
                .body(bytes);
    }
}
