package com.depositcock.deposit;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.depositcock.groupbuy.GroupBuyService;
import com.depositcock.support.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/** v1 입금 대조를 v2 댓글 주문에 그대로 쓴다 (2026-11-30 사용자 결정) */
class DepositFlowTest extends IntegrationTest {

    @Autowired
    DepositService depositService;

    @Autowired
    GroupBuyService groupBuyService;

    @Test
    void depositsMatchCommentOrdersByNicknameAndAlias() throws Exception {
        String postKey = uniquePostKey();
        long id = createGroupBuy(postKey, List.of(product("파프리카", null, 1900, "파프리카")));
        band.comment(postKey, "u-1", "꼭지맘 217-1505", "1", at(10, 1));
        band.comment(postKey, "u-2", "망고맘", "2", at(10, 2));
        band.comment(postKey, "u-3", "쏠", "1", at(10, 3));
        sync(id);

        depositService.saveDeposits(groupBuyService.get(id), DepositSource.CSV, "test.csv", List.of(
                new DepositLine(1, "꼭지맘", 1900, "2026-12-02 10:05", LocalDateTime.of(2026, 12, 2, 10, 5)),
                new DepositLine(2, "김지영", 3800, "2026-12-02 10:30", LocalDateTime.of(2026, 12, 2, 10, 30)),
                new DepositLine(3, "2171505", 1900, "2026-12-02 15:00", LocalDateTime.of(2026, 12, 2, 15, 0))));

        JsonNode match = getJson("/api/group-buys/" + id + "/deposits/match");
        JsonNode rows = match.get("rows");
        assertThat(status(rows, "꼭지맘")).isEqualTo("MATCHED");
        // 금액만 같은 입금: 3,800원 주문이 하나뿐이라 추천
        assertThat(status(rows, "김지영")).isEqualTo("SUGGESTED");

        long mango = orderOf(detail(id), "망고맘").get("id").asLong();
        long rowId = rowId(rows, "김지영");
        JsonNode confirm = postJson("/api/group-buys/" + id + "/deposits/confirm",
                Map.of("items", List.of(Map.of("rowId", rowId, "orderId", mango))));
        assertThat(confirm.get("confirmedCount").asInt()).isEqualTo(1);
        assertThat(orderOf(detail(id), "망고맘").get("paid").asBoolean()).isTrue();

        // 별칭 "김지영 → 망고맘" 이 저장돼 다음 공구에서 바로 자동 매칭된다
        String nextPost = uniquePostKey();
        Map<String, Object> body = groupBuyBody(nextPost, "두 번째 공구", List.of(product("사과", null, 5000, "사과")));
        long next = postJson("/api/group-buys", body).get("id").asLong();
        band.comment(nextPost, "u-2", "망고맘", "1", at(12, 0));
        sync(next);
        depositService.saveDeposits(groupBuyService.get(next), DepositSource.CSV, "next.csv", List.of(
                new DepositLine(1, "김지영", 5000, "2026-12-02 12:10", LocalDateTime.of(2026, 12, 2, 12, 10))));
        JsonNode nextRows = getJson("/api/group-buys/" + next + "/deposits/match").get("rows");
        assertThat(status(nextRows, "김지영")).isEqualTo("MATCHED");
        assertThat(nextRows.get(0).get("evidence").asText()).isEqualTo("저장된 별칭");
    }

    @Test
    void oneHourRuleUsesCommentTime() throws Exception {
        String postKey = uniquePostKey();
        long id = createGroupBuy(postKey, List.of(product("파프리카", null, 1900, "파프리카")));
        band.comment(postKey, "u-9", "딸기맘", "1", at(9, 0));
        sync(id);
        depositService.saveDeposits(groupBuyService.get(id), DepositSource.CSV, "t.csv", List.of(
                new DepositLine(1, "딸기맘", 1900, "2026-12-02 13:00", LocalDateTime.of(2026, 12, 2, 13, 0))));
        JsonNode row = getJson("/api/group-buys/" + id + "/deposits/match").get("rows").get(0);
        assertThat(row.get("status").asText()).isEqualTo("MATCHED");
        assertThat(row.get("checkNote").asText()).contains("1시간");
        assertThat(row.get("timeNote").asText()).contains("주문 4시간 뒤");
    }

    @Test
    void deletingGroupBuyRemovesItsData() throws Exception {
        String postKey = uniquePostKey();
        long id = createGroupBuy(postKey, List.of(product("파프리카", null, 1900, "파프리카")));
        band.comment(postKey, "u-del", "지울손님", "1", at(9, 0));
        sync(id);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/group-buys/" + id))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/group-buys/" + id))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNotFound());
    }

    private static String status(JsonNode rows, String name) {
        for (JsonNode r : rows) {
            if (r.get("depositorName").asText().equals(name)) {
                return r.get("status").asText();
            }
        }
        return null;
    }

    private static long rowId(JsonNode rows, String name) {
        for (JsonNode r : rows) {
            if (r.get("depositorName").asText().equals(name)) {
                return r.get("rowId").asLong();
            }
        }
        throw new AssertionError(name);
    }
}
