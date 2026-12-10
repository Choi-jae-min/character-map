package com.example.charactermap;

import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.MapMember;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.MemberRepository;
import com.example.charactermap.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 작품마다 주인 (2026-12-10 결정). 이름·장르는 작품 주인과 그 작품 관계도의 공동작업자만 고친다.
 * 남의 작품으로 관계도를 만들면 내 작품이 따로 생겨서, 다른 사람 관계도의 작품 이름을 바꿀 길이 없다.
 * 운영자는 작품 주인이거나 공동작업자여도 고치지 못한다.
 */
class WorkOwnershipTest extends ApiTest {
    @Autowired MemberRepository members;
    @Autowired TransactionTemplate tx;

    private long id(String json) {
        return Long.parseLong(json.replaceAll("(?s).*?\"id\":(\\d+).*", "$1"));
    }

    private long createWork(MockHttpSession s, String title) throws Exception {
        return id(body(mvc.perform(json(post("/api/works"), "{\"title\":\"" + title + "\",\"genre\":\"판타지\"}").session(s).with(csrf()))
                .andExpect(status().isCreated()).andReturn()));
    }

    private long createMap(MockHttpSession s, long workId) throws Exception {
        return id(body(mvc.perform(json(post("/api/maps"), "{\"workId\":" + workId + "}").session(s).with(csrf()))
                .andExpect(status().isCreated()).andReturn()));
    }

    private org.springframework.test.web.servlet.ResultActions rename(MockHttpSession s, long workId, String title) throws Exception {
        return mvc.perform(json(patch("/api/works/" + workId), "{\"title\":\"" + title + "\"}").session(s).with(csrf()));
    }

    @Test
    void ownerAndCollaboratorsEditOthersCannot() throws Exception {
        Account alice = member("alice"), carol = member("carol"), mallory = member("mallory");
        MockHttpSession a = login(alice), c = login(carol), m = login(mallory);
        long work = createWork(a, "앨리스 작품");
        long map = createMap(a, work);
        mvc.perform(get("/api/maps/" + map).session(a)).andExpect(jsonPath("$.workId").value(work)); // 내 작품이면 그대로

        rename(a, work, "앨리스 작품 2").andExpect(status().isOk()).andExpect(jsonPath("$.title").value("앨리스 작품 2"));
        rename(c, work, "남이 바꿈").andExpect(status().isForbidden());
        rename(m, work, "남이 바꿈").andExpect(status().isForbidden());
        mvc.perform(json(patch("/api/works/" + work), "{\"title\":\"비회원\"}").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(json(patch("/api/works/" + work), "{\"title\":\"운영자\"}").session(loginAdmin()).with(csrf()))
                .andExpect(status().isForbidden());

        // 공동작업자가 되면 고칠 수 있고, 빠지면 바로 못 고친다
        tx.executeWithoutResult(s -> members.save(new MapMember(maps.getOrThrow(map), carol, 1)));
        rename(c, work, "캐럴이 고침").andExpect(status().isOk());
        mvc.perform(json(patch("/api/works/" + work), "{\"genre\":\"\"}").session(c).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.genre").doesNotExist()); // "" = 장르 없음
        mvc.perform(delete("/api/maps/" + map + "/members/" + carol.getId()).session(a).with(csrf())).andExpect(status().isNoContent());
        rename(c, work, "빠진 뒤").andExpect(status().isForbidden());

        // 빈 이름은 안 됨
        rename(a, work, " ").andExpect(status().isBadRequest());
        mvc.perform(get("/api/works/" + work)).andExpect(jsonPath("$.title").value("캐럴이 고침"));
    }

    /** 남의 작품으로 관계도를 만들면 같은 이름·장르의 내 작품이 따로 생긴다. 원래 작품 주인은 내 관계도 작품을 못 고친다. */
    @Test
    void mapOnSomeoneElsesWorkGetsItsOwnWork() throws Exception {
        Account alice = member("alice"), bob = member("bob");
        MockHttpSession a = login(alice), b = login(bob);
        long work = createWork(a, "앨리스 작품 " + System.nanoTime());
        long bobMap = createMap(b, work);
        long bobWork = maps.findById(bobMap).orElseThrow().getWork().getId();
        assertThat(bobWork).isNotEqualTo(work);
        mvc.perform(get("/api/works/" + bobWork)).andExpect(jsonPath("$.genre").value("판타지"));

        rename(a, bobWork, "앨리스가 밥 것을").andExpect(status().isForbidden());
        rename(b, work, "밥이 앨리스 것을").andExpect(status().isForbidden());
        rename(b, bobWork, "밥 작품").andExpect(status().isOk());
        mvc.perform(get("/api/works/" + work)).andExpect(jsonPath("$.title").value(org.hamcrest.Matchers.startsWith("앨리스 작품")));
        mvc.perform(get("/api/works/" + bobWork + "/maps").session(b)).andExpect(jsonPath("$.canEdit").value(true));
        mvc.perform(get("/api/works/" + work + "/maps").session(b)).andExpect(jsonPath("$.canEdit").value(false));
    }

    /** 운영자 계정이 작품 주인이고 공동작업자여도 (예: 예시 데이터) 작품 정보를 고치지 못한다. */
    @Test
    void adminOwnerOrCollaboratorCannotEdit() throws Exception {
        Account admin = accounts.findFirstByRoleOrderByIdAsc(Account.Role.ADMIN).orElseThrow();
        Account dave = member("dave");
        long[] ids = new long[2];
        tx.executeWithoutResult(s -> {
            Work own = works.save(new Work("운영자 작품", admin));
            RelMap om = new RelMap(own, admin);
            om.addSnapshot("처음", "");
            maps.save(om);
            Work daves = works.save(new Work("데이브 작품", dave));
            RelMap dm = new RelMap(daves, dave);
            dm.addSnapshot("처음", "");
            maps.save(dm);
            members.save(new MapMember(dm, admin, 1));
            ids[0] = own.getId();
            ids[1] = daves.getId();
        });
        MockHttpSession boss = loginAdmin();
        for (long w : ids) {
            rename(boss, w, "운영자가 고침").andExpect(status().isForbidden());
            mvc.perform(get("/api/works/" + w + "/maps").session(boss)).andExpect(jsonPath("$.canEdit").value(false));
        }
    }

    /** 탈퇴하면 내 관계도와 함께 내 작품도 지워진다 (작품 주인 칸이 남은 계정을 가리키지 않게). */
    @Test
    void withdrawRemovesOwnWorks() throws Exception {
        Account erin = member("erin");
        MockHttpSession e = login(erin);
        long work = createWork(e, "에린 작품");
        createMap(e, work);
        mvc.perform(json(delete("/api/account"), "{\"password\":\"password-123\"}").session(e).with(csrf()))
                .andExpect(status().is2xxSuccessful());
        mvc.perform(get("/api/works/" + work)).andExpect(status().isNotFound());
        assertThat(accounts.findById(erin.getId())).isEmpty();
    }
}
