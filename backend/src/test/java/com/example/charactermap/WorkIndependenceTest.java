package com.example.charactermap;

import com.example.charactermap.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 같은 이름의 작품도 만들 때마다 따로인 작품이다 (2026-12-10 결정): 이름으로 합치거나 거절하지 않고, 번호가 각자 있다.
 * 관계도 주소(/api/maps/{id})는 그대로 열린다.
 */
class WorkIndependenceTest extends ApiTest {
    private long id(String json) {
        return Long.parseLong(json.replaceAll("(?s).*?\"id\":(\\d+).*", "$1"));
    }

    @Test
    void sameTitleMakesSeparateWorks() throws Exception {
        MockHttpSession a = login(member("alice")), b = login(member("bob"));
        String title = "같은 이름 " + System.nanoTime();
        long w1 = id(body(mvc.perform(json(post("/api/works"), "{\"title\":\"" + title + "\"}").session(a).with(csrf()))
                .andExpect(status().isCreated()).andReturn()));
        long w2 = id(body(mvc.perform(json(post("/api/works"), "{\"title\":\"" + title + "\"}").session(b).with(csrf()))
                .andExpect(status().isCreated()).andReturn()));
        long w3 = id(body(mvc.perform(json(post("/api/works"), "{\"title\":\" " + title.toUpperCase() + " \"}").session(a).with(csrf()))
                .andExpect(status().isCreated()).andReturn()));
        assertThat(w1).isNotEqualTo(w2).isNotEqualTo(w3);
        assertThat(w2).isNotEqualTo(w3);

        long m1 = id(body(mvc.perform(json(post("/api/maps"), "{\"workId\":" + w1 + "}").session(a).with(csrf()))
                .andExpect(status().isCreated()).andReturn()));
        long m2 = id(body(mvc.perform(json(post("/api/maps"), "{\"workId\":" + w2 + "}").session(b).with(csrf()))
                .andExpect(status().isCreated()).andReturn()));
        // 각자 자기 작품을 가리키고, 관계도 주소로 그대로 열린다
        mvc.perform(get("/api/maps/" + m1).session(a)).andExpect(status().isOk()).andExpect(jsonPath("$.workId").value(w1));
        mvc.perform(get("/api/maps/" + m2).session(b)).andExpect(status().isOk()).andExpect(jsonPath("$.workId").value(w2));
        mvc.perform(get("/api/works").param("q", title))
                .andExpect(jsonPath("$[*].id", hasItems((int) w1, (int) w2, (int) w3)));
    }

    /** 같은 작성자가 같은 작품 페이지에서 관계도를 또 만들어도 작품은 따로: 한쪽 이름을 고쳐도 다른 쪽은 그대로. */
    @Test
    void secondMapOfSameOwnerGetsItsOwnWork() throws Exception {
        MockHttpSession a = login(member("alice"));
        long w1 = id(body(mvc.perform(json(post("/api/works"), "{\"title\":\"처음 이름\",\"genre\":\"판타지\"}").session(a).with(csrf()))
                .andExpect(status().isCreated()).andReturn()));
        long m1 = id(body(mvc.perform(json(post("/api/maps"), "{\"workId\":" + w1 + "}").session(a).with(csrf()))
                .andExpect(status().isCreated()).andReturn()));
        long m2 = id(body(mvc.perform(json(post("/api/maps"), "{\"workId\":" + w1 + "}").session(a).with(csrf()))
                .andExpect(status().isCreated()).andReturn()));
        mvc.perform(get("/api/maps/" + m1).session(a)).andExpect(jsonPath("$.workId").value(w1));
        long w2 = Long.parseLong(body(mvc.perform(get("/api/maps/" + m2).session(a)).andExpect(status().isOk()).andReturn())
                .replaceAll("(?s).*?\"workId\":(\\d+).*", "$1"));
        assertThat(w2).isNotEqualTo(w1);
        mvc.perform(get("/api/works/" + w2)).andExpect(jsonPath("$.title").value("처음 이름")).andExpect(jsonPath("$.genre").value("판타지"));

        mvc.perform(json(patch("/api/works/" + w1), "{\"title\":\"고친 이름\"}").session(a).with(csrf())).andExpect(status().isOk());
        mvc.perform(get("/api/works/" + w1)).andExpect(jsonPath("$.title").value("고친 이름"));
        mvc.perform(get("/api/works/" + w2)).andExpect(jsonPath("$.title").value("처음 이름"));
    }
}
