package com.depositcock.settings;

import java.util.Map;

import com.depositcock.band.BandApiException;
import com.depositcock.support.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 설정 화면: 토큰 넣기·연결 확인, 가져오기 주기, 확인 댓글 문구 (13-5-6) */
class SettingsApiTest extends IntegrationTest {

    @Test
    void tokenIsCheckedThenSavedAndMasked() throws Exception {
        JsonNode connected = read(mvc.perform(withJson(put("/api/settings/band-token"),
                Map.of("token", "  ZQAAAbcdefghijklmnop1234  "))).andExpect(status().isOk()).andReturn());
        assertThat(connected.get("userName").asText()).isEqualTo("공구장");
        assertThat(connected.get("bands").get(0).get("name").asText()).isEqualTo("우리동네 공구");
        assertThat(settings.bandToken()).contains("ZQAAAbcdefghijklmnop1234");

        JsonNode view = getJson("/api/settings");
        assertThat(view.get("tokenMasked").asText()).isEqualTo("ZQAA…1234");
        assertThat(view.toString()).doesNotContain("bcdefghijklmnop");
    }

    @Test
    void wrongTokenIsNotSaved() throws Exception {
        band.failNext = BandApiException.of(10401, "Unauthorized");
        mvc.perform(withJson(put("/api/settings/band-token"), Map.of("token", "wrong-token-123")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BAND_TOKEN_INVALID"));
        assertThat(settings.bandToken()).contains("test-token");
    }

    @Test
    void syncIntervalRange() throws Exception {
        mvc.perform(withJson(put("/api/settings/sync"), Map.of("syncIntervalSeconds", 10, "callIntervalSeconds", 10)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("SYNC_INTERVAL_RANGE"));
        JsonNode saved = read(mvc.perform(withJson(put("/api/settings/sync"),
                Map.of("syncIntervalSeconds", 120, "callIntervalSeconds", 5))).andExpect(status().isOk()).andReturn());
        assertThat(saved.get("syncIntervalSeconds").asInt()).isEqualTo(120);
        assertThat(saved.get("callIntervalSeconds").asInt()).isEqualTo(5);
        settings.set(SettingKey.SYNC_INTERVAL_SECONDS, null);
        settings.set(SettingKey.CALL_INTERVAL_SECONDS, null);
    }

    @Test
    void replyTemplatesWithPreview() throws Exception {
        JsonNode saved = read(mvc.perform(withJson(put("/api/settings/replies"), Map.of(
                "orderEnabled", true, "orderTemplate", "{닉네임}님 {주문내용} 확인! {금액}",
                "cancelEnabled", false, "cancelTemplate", "{닉네임}님 취소 확인",
                "paidEnabled", true, "paidTemplate", "{닉네임}님 입금 확인"))).andExpect(status().isOk()).andReturn());
        assertThat(saved.get("replyOrderPreview").asText()).isEqualTo("꼭지맘 217-1505님 양념게장 1.5KG 2개 확인! 70,000원");
        assertThat(saved.get("replyCancelEnabled").asBoolean()).isFalse();
    }
}
