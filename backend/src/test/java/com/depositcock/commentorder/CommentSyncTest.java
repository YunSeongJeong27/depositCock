package com.depositcock.commentorder;

import java.util.List;
import java.util.Map;

import com.depositcock.band.BandApiException;
import com.depositcock.support.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 댓글 가져오기 → 집계 → 주문 자동 반영 (docs/v2/design.md 13-5-3) */
class CommentSyncTest extends IntegrationTest {

    String postKey;
    long id;
    long p1;
    long p2;
    long p3;

    @BeforeEach
    void setUp() throws Exception {
        postKey = uniquePostKey();
        id = createGroupBuy(postKey, List.of(
                product("양념게장", "1.5KG", 35000, "양념게장", "양념개장", "양게", "양개"),
                product("간장게장", "1.5KG", 33000, "간장게장", "간장"),
                product("양념게장", "3KG", 65000, "양념게장")));
        JsonNode products = getJson("/api/group-buys/" + id).get("products");
        p1 = products.get(0).get("id").asLong();
        p2 = products.get(1).get("id").asLong();
        p3 = products.get(2).get("id").asLong();
    }

    @Test
    void createsOrdersFromComments() throws Exception {
        band.comment(postKey, "u-a", "꼭지맘 217-1505", "1번 2개", at(10, 1));
        band.comment(postKey, "u-b", "망고맘", "양게 1개 간장 1개", at(10, 2));
        band.comment(postKey, "u-c", "쏠", "2개요", at(10, 3));
        band.comment(postKey, "seller-key", "공구장", "공지: 댓글로 주문해 주세요 1번 1개", at(10, 4));
        band.comment(postKey, "u-admin", "부매니저", "3번 1개", at(10, 5));
        band.comment(postKey, "u-d", "신지", "양념게장 3키로", at(10, 6));

        JsonNode result = sync(id);
        assertThat(result.get("fetched").asInt()).isEqualTo(6);
        assertThat(result.get("ordersCreated").asInt()).isEqualTo(3);

        JsonNode detail = detail(id);
        assertThat(detail.get("orders")).hasSize(3);
        JsonNode a = orderOf(detail, "꼭지맘 217-1505");
        assertThat(a.get("nickname").asText()).isEqualTo("꼭지맘");
        assertThat(a.get("unitAddress").asText()).isEqualTo("217-1505");
        assertThat(a.get("expectedAmount").asInt()).isEqualTo(70000);
        assertThat(a.get("orderedAt").asText()).startsWith("2026-12-02T10:01");
        JsonNode b = orderOf(detail, "망고맘");
        assertThat(b.get("expectedAmount").asInt()).isEqualTo(35000 + 33000);
        JsonNode d = orderOf(detail, "신지");
        assertThat(d.get("items").get(0).get("productName").asText()).isEqualTo("양념게장 3KG");
        assertThat(detail.get("dashboard").get("reviewCount").asInt()).isEqualTo(1);
        assertThat(detail.get("dashboard").get("totalAmount").asLong()).isEqualTo(70000 + 68000 + 65000);

        JsonNode comments = getJson("/api/group-buys/" + id + "/comments");
        assertThat(comments.get("reviewCount").asInt()).isEqualTo(1);
        assertThat(labels(comments)).contains("판매자 댓글", "관리자 댓글");
    }

    @Test
    void followsEditsCancelsAndReorders() throws Exception {
        String a1 = band.comment(postKey, "u-a", "A", "1번 2개", at(10, 1));
        band.comment(postKey, "u-b", "B", "2번 1개", at(10, 2));
        sync(id);

        band.edit(postKey, a1, "1번 3개");
        band.comment(postKey, "u-b", "B", "취소할게요", at(10, 10));
        JsonNode result = sync(id);
        assertThat(result.get("ordersChanged").asInt()).isEqualTo(1);
        assertThat(result.get("ordersCancelled").asInt()).isEqualTo(1);
        JsonNode detail = detail(id);
        assertThat(orderOf(detail, "A").get("totalQuantity").asInt()).isEqualTo(3);
        JsonNode b = orderOf(detail, "B");
        assertThat(b.get("active").asBoolean()).isFalse();
        assertThat(b.get("cancelledBy").asText()).isEqualTo("COMMENT");

        band.comment(postKey, "u-b", "B", "2번 2개 다시 주문할게요", at(10, 20));
        sync(id);
        b = orderOf(detail(id), "B");
        assertThat(b.get("active").asBoolean()).isTrue();
        assertThat(b.get("totalQuantity").asInt()).isEqualTo(2);
        assertThat(b.get("amountSetAt").asText()).startsWith("2026-12-02T10:20");
        assertThat(b.get("changes").get(b.get("changes").size() - 1).get("summary").asText()).startsWith("댓글로 다시 주문");
    }

    @Test
    void deletedCommentsLeaveTheTotal() throws Exception {
        String a1 = band.comment(postKey, "u-a", "A", "1번 2개", at(10, 1));
        sync(id);
        band.delete(postKey, a1);
        JsonNode result = sync(id);
        assertThat(result.get("removedComments").asInt()).isEqualTo(1);
        assertThat(orderOf(detail(id), "A").get("active").asBoolean()).isFalse();
    }

    @Test
    void paidOrderIsNotChangedButMarked() throws Exception {
        band.comment(postKey, "u-a", "A", "1번 2개", at(10, 1));
        sync(id);
        long orderId = orderOf(detail(id), "A").get("id").asLong();
        mvc.perform(withJson(post("/api/group-buys/" + id + "/orders/" + orderId + "/manual-paid"),
                Map.of("depositorName", "김에이", "amount", 70000))).andExpect(status().isOk());

        band.comment(postKey, "u-a", "A", "2번 1개 추가요", at(11, 0));
        sync(id);
        JsonNode a = orderOf(detail(id), "A");
        assertThat(a.get("totalQuantity").asInt()).isEqualTo(2);
        assertThat(a.get("commentDiffers").asBoolean()).isTrue();
        assertThat(detail(id).get("dashboard").get("mismatchCount").asInt()).isEqualTo(1);
        mvc.perform(post("/api/group-buys/" + id + "/orders/" + orderId + "/follow-comments"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PAID_CANNOT_EDIT"));

        // 입금 확정을 취소하면 다시 댓글대로 맞출 수 있다
        mvc.perform(post("/api/group-buys/" + id + "/orders/" + orderId + "/unconfirm-paid")).andExpect(status().isOk());
        mvc.perform(post("/api/group-buys/" + id + "/orders/" + orderId + "/follow-comments")).andExpect(status().isOk());
        a = orderOf(detail(id), "A");
        assertThat(a.get("expectedAmount").asInt()).isEqualTo(70000 + 33000);
        assertThat(a.get("commentDiffers").asBoolean()).isFalse();
    }

    @Test
    void sellerEditStopsAutoUpdates() throws Exception {
        band.comment(postKey, "u-a", "A", "1번 2개", at(10, 1));
        sync(id);
        long orderId = orderOf(detail(id), "A").get("id").asLong();
        mvc.perform(withJson(put("/api/group-buys/" + id + "/orders/" + orderId),
                Map.of("items", List.of(Map.of("productId", p2, "quantity", 1)), "depositorName", "김에이")))
                .andExpect(status().isOk());
        band.comment(postKey, "u-a", "A", "1번 1개 더", at(10, 5));
        sync(id);
        JsonNode a = orderOf(detail(id), "A");
        assertThat(a.get("manual").asBoolean()).isTrue();
        assertThat(a.get("items").get(0).get("productId").asLong()).isEqualTo(p2);
        assertThat(a.get("commentDiffers").asBoolean()).isTrue();
        assertThat(a.get("depositorName").asText()).isEqualTo("김에이");

        mvc.perform(post("/api/group-buys/" + id + "/orders/" + orderId + "/follow-comments")).andExpect(status().isOk());
        a = orderOf(detail(id), "A");
        assertThat(a.get("manual").asBoolean()).isFalse();
        assertThat(a.get("totalQuantity").asInt()).isEqualTo(3);
    }

    @Test
    void sellerResolvesReviewComment() throws Exception {
        band.comment(postKey, "u-c", "C", "양념게장 2개요", at(10, 1));
        sync(id);
        JsonNode comments = getJson("/api/group-buys/" + id + "/comments");
        JsonNode review = comments.get("comments").get(0);
        assertThat(review.get("type").asText()).isEqualTo("REVIEW");
        assertThat(detail(id).get("orders")).isEmpty();

        mvc.perform(withJson(put("/api/group-buys/" + id + "/comments/" + review.get("id").asLong() + "/resolution"),
                Map.of("items", List.of(Map.of("productId", p3, "quantity", 2)), "notOrder", false)))
                .andExpect(status().isOk());
        JsonNode c = orderOf(detail(id), "C");
        assertThat(c.get("expectedAmount").asInt()).isEqualTo(130000);
        assertThat(getJson("/api/group-buys/" + id + "/comments").get("reviewCount").asInt()).isZero();

        // 다시 가져와도 판매자가 정한 값은 남는다
        sync(id);
        assertThat(orderOf(detail(id), "C").get("expectedAmount").asInt()).isEqualTo(130000);

        // 되돌리면 다시 확인 필요 → 주문은 취소된다
        mvc.perform(delete("/api/group-buys/" + id + "/comments/" + review.get("id").asLong() + "/resolution"))
                .andExpect(status().isOk());
        assertThat(orderOf(detail(id), "C").get("active").asBoolean()).isFalse();
    }

    @Test
    void readsAllPages() throws Exception {
        band.pageSize = 2;
        for (int i = 0; i < 5; i++) {
            band.comment(postKey, "u-" + i, "구매자" + i, "1번 1개", at(10, i));
        }
        assertThat(sync(id).get("fetched").asInt()).isEqualTo(5);
        assertThat(detail(id).get("orders")).hasSize(5);
    }

    @Test
    void keywordChangeReappliesWithoutCallingBand() throws Exception {
        band.comment(postKey, "u-a", "A", "꽃게 2개", at(10, 1));
        sync(id);
        assertThat(detail(id).get("orders")).isEmpty();
        int calls = band.calls.size();

        Map<String, Object> body = groupBuyBody(postKey, "게장 공구", List.of(
                withId(product("양념게장", "1.5KG", 35000, "양념게장", "꽃게"), p1),
                withId(product("간장게장", "1.5KG", 33000, "간장게장", "간장"), p2),
                withId(product("양념게장", "3KG", 65000, "양념게장"), p3)));
        mvc.perform(withJson(put("/api/group-buys/" + id), body)).andExpect(status().isOk());
        assertThat(orderOf(detail(id), "A").get("totalQuantity").asInt()).isEqualTo(2);
        assertThat(band.calls).hasSize(calls);
    }

    @Test
    void bandErrorIsShownOnGroupBuy() throws Exception {
        band.failNext = BandApiException.of(60204, "This Band did not allow access by the user.");
        mvc.perform(post("/api/group-buys/" + id + "/sync")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAND_NOT_ACCESSIBLE"));
        assertThat(getJson("/api/group-buys/" + id).get("syncError").asText()).contains("60204");
        sync(id);
        assertThat(getJson("/api/group-buys/" + id).get("syncError").isNull()).isTrue();
    }

    @Test
    void closedGroupBuyIsNotSynced() throws Exception {
        mvc.perform(post("/api/group-buys/" + id + "/close")).andExpect(status().isOk());
        mvc.perform(post("/api/group-buys/" + id + "/sync")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("GROUP_BUY_CLOSED"));
    }

    @Test
    void purgeCommentsKeepsOrders() throws Exception {
        band.comment(postKey, "u-a", "A", "1번 2개", at(10, 1));
        sync(id);
        mvc.perform(delete("/api/group-buys/" + id + "/comments")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PURGE_ONLY_CLOSED"));
        mvc.perform(post("/api/group-buys/" + id + "/close")).andExpect(status().isOk());
        mvc.perform(delete("/api/group-buys/" + id + "/comments")).andExpect(status().isOk());
        JsonNode detail = detail(id);
        assertThat(detail.get("orders")).hasSize(1);
        assertThat(orderOf(detail, "A").get("active").asBoolean()).isTrue();
        assertThat(detail.get("dashboard").get("commentCount").asInt()).isZero();
        assertThat(detail.get("groupBuy").get("commentsPurgedAt").isNull()).isFalse();
        mvc.perform(post("/api/group-buys/" + id + "/open")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REOPEN_AFTER_PURGE"));
    }

    private static Map<String, Object> withId(Map<String, Object> product, long id) {
        product.put("id", id);
        return product;
    }

    private static List<String> labels(JsonNode comments) {
        List<String> labels = new java.util.ArrayList<>();
        comments.get("comments").forEach(c -> {
            if (!c.get("excludedLabel").isNull()) {
                labels.add(c.get("excludedLabel").asText());
            }
        });
        return labels;
    }
}
