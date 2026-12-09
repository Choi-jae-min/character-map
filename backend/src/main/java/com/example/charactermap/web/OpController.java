package com.example.charactermap.web;

import com.example.charactermap.security.CurrentUser;
import com.example.charactermap.security.Login;
import com.example.charactermap.service.AccessGuard;
import com.example.charactermap.service.OpService;
import com.example.charactermap.web.dto.Op;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * 관계도 고치기는 모두 여기로 한 줄씩 (정책 5장). 사진만 바이너리라 CardController에 있다.
 * 응답은 다른 멤버에게 가는 알림과 같은 JSON {"t":"op","seq","type","by","clientOpId","snapshotId","data"}.
 */
@RestController
@RequestMapping("/api/maps/{id}/ops")
public class OpController {
    private final OpService ops;
    private final AccessGuard guard;

    public OpController(OpService ops, AccessGuard guard) {
        this.ops = ops;
        this.guard = guard;
    }

    @PostMapping
    public ResponseEntity<String> apply(@PathVariable Long id, @RequestBody Op body) {
        Login me = CurrentUser.require();
        return json(ops.apply(id, me.id(), me.username(), body));
    }

    /** 연결이 끊겼던 동안의 연산 (실시간 연결의 hello와 같다). */
    @GetMapping
    public ResponseEntity<String> since(@PathVariable Long id, @RequestParam(defaultValue = "0") long after) {
        guard.edit(id);
        return json(ops.since(id, Math.max(0, after)).json());
    }

    private static ResponseEntity<String> json(String body) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(body);
    }
}
