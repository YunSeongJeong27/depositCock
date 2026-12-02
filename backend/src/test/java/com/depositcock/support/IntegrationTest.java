package com.depositcock.support;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import com.depositcock.settings.SettingKey;
import com.depositcock.settings.Settings;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 통합 테스트 공통: H2 메모리 DB + MockMvc + 가짜 밴드. 테스트마다 DB 를 비우지 않으므로 밴드 글 key 는 테스트마다 다르게 만든다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestConfig.class)
public abstract class IntegrationTest {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected FakeBandApi band;

    @Autowired
    protected Settings settings;

    @BeforeEach
    void resetBand() {
        band.reset();
        settings.set(SettingKey.BAND_TOKEN, "test-token");
        settings.set(SettingKey.BAND_USER_NAME, FakeBandApi.SELLER_NAME);
        settings.set(SettingKey.BAND_USER_KEY, FakeBandApi.SELLER_KEY);
        for (SettingKey key : List.of(SettingKey.REPLY_ORDER_ENABLED, SettingKey.REPLY_CANCEL_ENABLED,
                SettingKey.REPLY_PAID_ENABLED, SettingKey.REPLY_ORDER_TEMPLATE, SettingKey.REPLY_CANCEL_TEMPLATE,
                SettingKey.REPLY_PAID_TEMPLATE)) {
            settings.set(key, null);
        }
    }

    protected static String uniquePostKey() {
        return "post-" + System.nanoTime() + "-" + SEQUENCE.incrementAndGet();
    }

    protected String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    protected JsonNode read(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        return body.isEmpty() ? objectMapper.nullNode() : objectMapper.readTree(body);
    }

    protected MockHttpServletRequestBuilder withJson(MockHttpServletRequestBuilder builder, Object body) throws Exception {
        return builder.contentType(MediaType.APPLICATION_JSON).content(json(body));
    }

    protected JsonNode getJson(String url) throws Exception {
        return read(mvc.perform(get(url)).andExpect(status().isOk()).andReturn());
    }

    protected JsonNode postJson(String url, Object body) throws Exception {
        return read(mvc.perform(withJson(post(url), body)).andExpect(status().isOk()).andReturn());
    }

    /** 상품 한 줄 (번호는 목록 순서) */
    protected static Map<String, Object> product(String name, String size, int price, String... keywords) {
        Map<String, Object> p = new HashMap<>();
        p.put("name", name);
        p.put("sizeText", size);
        p.put("unitPrice", price);
        p.put("stockLimit", null);
        p.put("keywords", List.of(keywords));
        return p;
    }

    protected static Map<String, Object> groupBuyBody(String postKey, String title, List<Map<String, Object>> products) {
        Map<String, Object> body = new HashMap<>();
        body.put("bandKey", "band-1");
        body.put("bandName", "우리동네 공구");
        body.put("postKey", postKey);
        body.put("postSummary", "공구 글 본문");
        body.put("title", title);
        body.put("closeAt", null);
        body.put("numberKeywords", true);
        body.put("bankName", "토스뱅크");
        body.put("accountNumber", "1000-" + Math.abs(postKey.hashCode() % 10000) + "-0000");
        body.put("accountHolder", "홍길동");
        body.put("adminNames", "부매니저");
        body.put("products", new ArrayList<>(products));
        return body;
    }

    /** 공구를 만들고 id 를 돌려준다 */
    protected long createGroupBuy(String postKey, List<Map<String, Object>> products) throws Exception {
        return postJson("/api/group-buys", groupBuyBody(postKey, "게장 공구", products)).get("id").asLong();
    }

    protected JsonNode sync(long groupBuyId) throws Exception {
        return postJson("/api/group-buys/" + groupBuyId + "/sync", Map.of());
    }

    protected JsonNode detail(long groupBuyId) throws Exception {
        return getJson("/api/group-buys/" + groupBuyId + "/detail");
    }

    protected static JsonNode orderOf(JsonNode detail, String bandName) {
        for (JsonNode o : detail.get("orders")) {
            if (o.get("bandName").asText().equals(bandName)) {
                return o;
            }
        }
        return null;
    }

    protected static LocalDateTime at(int hour, int minute) {
        return LocalDateTime.of(2026, 12, 2, hour, minute);
    }
}
