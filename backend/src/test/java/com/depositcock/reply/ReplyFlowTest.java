package com.depositcock.reply;

import java.util.List;
import java.util.Map;

import com.depositcock.settings.SettingKey;
import com.depositcock.support.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 확인 댓글: 구매자별 합계로 초안 → 판매자가 [보내기] → 밴드에 달기 → 찾아서 지우기 (13-5-4) */
class ReplyFlowTest extends IntegrationTest {

    @Autowired
    ReplySender sender;

    String postKey;
    long id;

    @BeforeEach
    void setUp() throws Exception {
        postKey = uniquePostKey();
        id = createGroupBuy(postKey, List.of(
                product("양념게장", "1.5KG", 35000, "양념게장", "양게"),
                product("간장게장", "1.5KG", 33000, "간장")));
    }

    JsonNode replies() throws Exception {
        return getJson("/api/group-buys/" + id + "/replies");
    }

    @Test
    void draftsAreMadePerBuyerAndSentOnRequest() throws Exception {
        band.comment(postKey, "u-a", "꼭지맘 217-1505", "1번 1개", at(10, 1));
        band.comment(postKey, "u-a", "꼭지맘 217-1505", "간장 1개 추가요", at(10, 2));
        band.comment(postKey, "u-b", "망고맘", "양게 2개", at(10, 3));
        sync(id);

        JsonNode pending = replies().get("pending");
        assertThat(pending).hasSize(2); // 구매자별 하나 (꼭지맘 댓글 2개 → 확인 댓글 1개)
        JsonNode first = pending.get(0);
        assertThat(first.get("kind").asText()).isEqualTo("ORDER");
        assertThat(first.get("body").asText())
                .contains("꼭지맘 217-1505님", "양념게장 1.5KG 1개, 간장게장 1.5KG 1개", "68,000원", "토스뱅크", "홍길동");
        assertThat(band.created).isEmpty(); // 판매자가 누르기 전에는 달지 않는다

        // 문구를 고친 뒤 보내기
        mvc.perform(withJson(put("/api/group-buys/" + id + "/replies/" + first.get("id").asLong()),
                Map.of("body", "꼭지맘님 주문 확인했어요!"))).andExpect(status().isOk());
        postJson("/api/group-buys/" + id + "/replies/send-all", Map.of());
        assertThat(replies().get("sending")).hasSize(2);
        assertThat(sender.sendQueued(10)).isEqualTo(2);
        assertThat(band.created).extracting(c -> c[2]).contains("꼭지맘님 주문 확인했어요!");
        assertThat(replies().get("pending")).isEmpty();

        // 다음 가져오기 때 보낸 댓글을 찾아 두고, 판매자 댓글이라 주문 집계에는 안 들어간다
        sync(id);
        JsonNode done = replies().get("done");
        JsonNode sent = done.get(0);
        assertThat(sent.get("canRemove").asBoolean()).isTrue();
        assertThat(detail(id).get("orders")).hasSize(2);

        mvc.perform(post("/api/group-buys/" + id + "/replies/" + sent.get("id").asLong() + "/remove-from-band"))
                .andExpect(status().isOk());
        assertThat(band.removed).hasSize(1);
        mvc.perform(post("/api/group-buys/" + id + "/replies/" + sent.get("id").asLong() + "/remove-from-band"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REPLY_ALREADY_REMOVED"));
    }

    @Test
    void changedOrderGetsNewDraftAndUnsentDraftIsUpdated() throws Exception {
        band.comment(postKey, "u-a", "A", "1번 1개", at(10, 1));
        sync(id);
        long draftId = replies().get("pending").get(0).get("id").asLong();

        // 보내기 전에 주문이 바뀌면 같은 초안의 문구가 바뀐다
        band.comment(postKey, "u-a", "A", "1번 1개 더", at(10, 2));
        sync(id);
        JsonNode pending = replies().get("pending");
        assertThat(pending).hasSize(1);
        assertThat(pending.get(0).get("id").asLong()).isEqualTo(draftId);
        assertThat(pending.get(0).get("body").asText()).contains("2개", "70,000원");

        // 보낸 뒤 바뀌면 새 초안
        postJson("/api/group-buys/" + id + "/replies/send", Map.of("ids", List.of(draftId)));
        sender.sendQueued(10);
        band.comment(postKey, "u-a", "A", "간장 1개도요", at(10, 3));
        sync(id);
        pending = replies().get("pending");
        assertThat(pending).hasSize(1);
        assertThat(pending.get(0).get("id").asLong()).isNotEqualTo(draftId);

        // 취소하면 안 보낸 주문 확인은 건너뛰고, 취소 확인이 생긴다 (주문 확인을 보낸 적이 있으므로)
        band.comment(postKey, "u-a", "A", "다 취소할게요", at(10, 4));
        sync(id);
        pending = replies().get("pending");
        assertThat(pending).hasSize(1);
        assertThat(pending.get(0).get("kind").asText()).isEqualTo("CANCEL");
    }

    @Test
    void paidDraftFollowsDepositConfirmation() throws Exception {
        band.comment(postKey, "u-a", "A", "1번 1개", at(10, 1));
        sync(id);
        postJson("/api/group-buys/" + id + "/replies/skip-all", Map.of());
        long orderId = orderOf(detail(id), "A").get("id").asLong();
        mvc.perform(withJson(post("/api/group-buys/" + id + "/orders/" + orderId + "/manual-paid"),
                Map.of("depositorName", "김에이", "amount", 35000))).andExpect(status().isOk());
        JsonNode pending = replies().get("pending");
        assertThat(pending).hasSize(1);
        assertThat(pending.get(0).get("kind").asText()).isEqualTo("PAID");
        assertThat(pending.get(0).get("body").asText()).contains("35,000원 입금 확인");

        mvc.perform(post("/api/group-buys/" + id + "/orders/" + orderId + "/unconfirm-paid")).andExpect(status().isOk());
        assertThat(replies().get("pending")).isEmpty();
    }

    @Test
    void disabledKindIsNotDrafted() throws Exception {
        settings.set(SettingKey.REPLY_ORDER_ENABLED, "false");
        band.comment(postKey, "u-a", "A", "1번 1개", at(10, 1));
        sync(id);
        assertThat(replies().get("pending")).isEmpty();
    }

    @Test
    void failedSendIsShownAndCanBeRetried() throws Exception {
        band.comment(postKey, "u-a", "A", "1번 1개", at(10, 1));
        sync(id);
        postJson("/api/group-buys/" + id + "/replies/send-all", Map.of());
        band.failNext = com.depositcock.band.BandApiException.of(3001, "Exceeded chareacter limit");
        sender.sendQueued(10);
        JsonNode failed = replies().get("pending").get(0);
        assertThat(failed.get("status").asText()).isEqualTo("FAILED");
        assertThat(failed.get("error").asText()).contains("글자 수");
        postJson("/api/group-buys/" + id + "/replies/send", Map.of("ids", List.of(failed.get("id").asLong())));
        assertThat(sender.sendQueued(10)).isEqualTo(1);
    }
}
