package com.example.charactermap.web;

import com.example.charactermap.security.CurrentUser;
import com.example.charactermap.service.HomeService;
import com.example.charactermap.web.dto.HomeDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 홈 화면 */
@RestController
@RequestMapping("/api/home")
public class HomeController {
    private final HomeService home;

    public HomeController(HomeService home) {
        this.home = home;
    }

    /** 내 관계도 목록(최근에 고친 순)과 숫자 */
    @GetMapping
    public HomeDto get() {
        return home.home(CurrentUser.idOrNull());
    }
}
