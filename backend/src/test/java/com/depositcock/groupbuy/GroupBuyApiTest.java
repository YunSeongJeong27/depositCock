package com.depositcock.groupbuy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.depositcock.band.BandModels.Author;
import com.depositcock.band.BandModels.Post;
import com.depositcock.support.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 공구 등록: 밴드 → 글 고르기 → 상품·자동 인식 문구 (13-5-1) */
class GroupBuyApiTest extends IntegrationTest {

    @Test
    void createShowsGuideTextAndSharedKeywordNotice() throws Exception {
        String postKey = uniquePostKey();
        JsonNode created = postJson("/api/group-buys", groupBuyBody(postKey, "게장 공구", List.of(
                product("양념게장", "1.5KG", 35000, "양념게장", "양념개장", "양게", "양개"),
                product("간장게장", "1.5KG", 33000, "간장게장"),
                product("양념게장", "3KG", 65000, "양념게장"))));
        assertThat(created.get("sellerName").asText()).isEqualTo("공구장");
        assertThat(created.get("guideText").asText()).isEqualTo("""
                📌 주문 방법
                댓글에 상품 번호와 수량을 적어 주세요. 바로 주문 접수됩니다.
                예) 1번 2개 / 2번 1개
                1번 양념게장 1.5KG 35,000원
                2번 간장게장 1.5KG 33,000원
                3번 양념게장 3KG 65,000원""");
        assertThat(created.get("keywordNotices").get(0).asText()).contains("'양념게장'", "1번·3번");
        assertThat(created.get("products").get(0).get("keywords")).hasSize(4);

        mvc.perform(withJson(post("/api/group-buys"), groupBuyBody(postKey, "또 등록", List.of(
                        product("양념게장", null, 35000)))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GROUP_BUY_POST_TAKEN"));
    }

    @Test
    void wrongSizeIsRejected() throws Exception {
        mvc.perform(withJson(post("/api/group-buys"), groupBuyBody(uniquePostKey(), "공구", List.of(
                        product("양념게장", "한 통", 35000)))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PRODUCT_SIZE_INVALID"));
        mvc.perform(withJson(post("/api/group-buys"), groupBuyBody(uniquePostKey(), "공구", List.of())))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PRODUCT_REQUIRED"));
    }

    @Test
    void bandAndPostListHideToken() throws Exception {
        band.post("band-1", new Post("p-1", "band-1", "🦀 게장 공구\n1번 양념게장", new Author("seller-key", "공구장", null, "leader"),
                3, LocalDateTime.of(2026, 12, 1, 9, 0)));
        JsonNode bands = getJson("/api/band/bands");
        assertThat(bands.get(0).get("bandKey").asText()).isEqualTo("band-1");
        JsonNode posts = getJson("/api/band/bands/band-1/posts");
        assertThat(posts.get("posts").get(0).get("title").asText()).isEqualTo("🦀 게장 공구");
        assertThat(posts.toString()).doesNotContain("test-token");
    }

    @Test
    void listShowsCounts() throws Exception {
        String postKey = uniquePostKey();
        long id = createGroupBuy(postKey, List.of(product("파프리카", null, 1900, "파프리카")));
        band.comment(postKey, "u-1", "망고맘", "2", at(10, 0));
        band.comment(postKey, "u-2", "쏠", "한박스요", at(10, 1));
        sync(id);
        JsonNode list = getJson("/api/group-buys");
        JsonNode mine = null;
        for (JsonNode g : list) {
            if (g.get("id").asLong() == id) {
                mine = g;
            }
        }
        assertThat(mine).isNotNull();
        assertThat(mine.get("dashboard").get("orderCount").asInt()).isEqualTo(1);
        assertThat(mine.get("dashboard").get("reviewCount").asInt()).isEqualTo(1);
        assertThat(mine.get("dashboard").get("pendingReplyCount").asLong()).isEqualTo(1);
    }

    @Test
    void excelDownload() throws Exception {
        String postKey = uniquePostKey();
        long id = createGroupBuy(postKey, List.of(product("파프리카", null, 1900, "파프리카")));
        band.comment(postKey, "u-1", "망고맘", "2", at(10, 0));
        sync(id);
        byte[] xlsx = mvc.perform(get("/api/group-buys/" + id + "/export.xlsx")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(xlsx.length).isGreaterThan(1000);
    }

    @Test
    void tokenIsRequired() throws Exception {
        settings.set(com.depositcock.settings.SettingKey.BAND_TOKEN, null);
        mvc.perform(withJson(post("/api/group-buys"), groupBuyBody(uniquePostKey(), "공구", List.of(
                        product("양념게장", null, 35000)))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BAND_TOKEN_REQUIRED"));
        assertThat(Map.of()).isEmpty();
    }
}
