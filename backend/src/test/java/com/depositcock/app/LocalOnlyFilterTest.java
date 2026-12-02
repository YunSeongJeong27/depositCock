package com.depositcock.app;

import com.depositcock.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 판매자 브라우저의 다른 웹사이트가 입금콕 API 를 부르지 못하게 (13-5-9) */
class LocalOnlyFilterTest extends IntegrationTest {

    @Test
    void requestWithoutAppHeaderIsRejected() throws Exception {
        mvc.perform(post("/api/group-buys/1/sync").header(LocalOnlyFilter.HEADER, "other"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("LOCAL_ONLY"));
    }

    @Test
    void otherHostNameIsRejected() throws Exception {
        mvc.perform(get("/api/settings").header("Host", "evil.example.com"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/settings").header("Host", "localhost:17080")).andExpect(status().isOk());
        mvc.perform(get("/api/settings").header("Host", "127.0.0.1:17080")).andExpect(status().isOk());
    }

    @Test
    void pingNeedsNoHeader() throws Exception {
        mvc.perform(get("/api/app/ping").header(LocalOnlyFilter.HEADER, "")).andExpect(status().isOk())
                .andExpect(jsonPath("$.app").value("depositcock"));
    }

    @Test
    void localHostNames() {
        assertThat(LocalOnlyFilter.isLocalHost("localhost")).isTrue();
        assertThat(LocalOnlyFilter.isLocalHost("127.0.0.1")).isTrue();
        assertThat(LocalOnlyFilter.isLocalHost("[::1]")).isTrue();
        assertThat(LocalOnlyFilter.isLocalHost("localhost:17080")).isTrue();
        assertThat(LocalOnlyFilter.isLocalHost("evil.com")).isFalse();
        assertThat(LocalOnlyFilter.isLocalHost("localhost.evil.com")).isFalse();
        assertThat(LocalOnlyFilter.isLocalHost(null)).isFalse();
    }
}
