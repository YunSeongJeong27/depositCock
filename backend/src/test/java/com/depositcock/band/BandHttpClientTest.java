package com.depositcock.band;

import java.util.Map;

import com.depositcock.band.BandModels.Comment;
import com.depositcock.band.BandModels.Page;
import com.depositcock.common.AppProperties;
import com.depositcock.common.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.hamcrest.Matchers.startsWith;

/**
 * 밴드 응답 읽기 (공식 가이드 응답 예시 그대로, docs/v2/밴드API-가이드-원문.md). 실제 밴드 서버 호출은 맥북에서 확인 (10-1)
 */
class BandHttpClientTest {

    MockRestServiceServer server;
    BandHttpClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        BandCallGate gate = new BandCallGate(() -> 1, nanos -> { }, System::nanoTime);
        client = new BandHttpClient(builder, new AppProperties("Asia/Seoul", 17080, "./data", false, false,
                new AppProperties.Band("https://openapi.band.us")), gate, new ObjectMapper());
    }

    @Test
    void commentsWithGuideExample() {
        server.expect(requestTo(startsWith("https://openapi.band.us/v2/band/post/comments?")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(queryParam("access_token", "ZQ%2Bab%2Fc%3D"))
                .andExpect(queryParam("band_key", "bxx"))
                .andExpect(queryParam("sort", "%2Bcreated_at"))
                .andRespond(withSuccess("""
                        {"result_code":1,"result_data":{"paging":{"previous_params":null,"next_params":{
                        "after":"AABsFASmeIbSAib8KSzihCBC","post_key":"pxx","band_key":"bxx","access_token":"xxxx"}},
                        "items":[{"content":"This is content... <band:refer user_no=\\"122\\">Sujan</band:refer>","sticker":null,
                        "photo":null,"comment_key":"AADGZXHAFeWdd1NaGsc5hN07","emotion_count":1,
                        "author":{"name":"Jordan Lee  ","description":"ㅋㅋ","profile_image_url":"http://x"},
                        "created_at":1444110980000,"is_audio_comment":false}],"update_param":{}}}
                        """, MediaType.APPLICATION_JSON));
        Page<Comment> page = client.comments("ZQ+ab/c=", "bxx", "pxx", null);
        assertThat(page.items()).hasSize(1);
        Comment c = page.items().get(0);
        assertThat(c.commentKey()).isEqualTo("AADGZXHAFeWdd1NaGsc5hN07");
        assertThat(c.author().name()).isEqualTo("Jordan Lee");
        assertThat(c.author().userKey()).isNull();
        assertThat(c.createdAt()).isEqualTo("2015-10-06T14:56:20");
        assertThat(page.nextParams()).containsEntry("after", "AABsFASmeIbSAib8KSzihCBC");
        server.verify();
    }

    @Test
    void nextPageUsesNextParams() {
        server.expect(requestTo(startsWith("https://openapi.band.us/v2/band/post/comments?")))
                .andExpect(queryParam("after", "AAB"))
                .andExpect(queryParam("access_token", "tok"))
                .andRespond(withSuccess("{\"result_code\":1,\"result_data\":{\"paging\":{\"next_params\":null},\"items\":[]}}",
                        MediaType.APPLICATION_JSON));
        Page<Comment> page = client.comments("tok", "b", "p", Map.of("after", "AAB", "band_key", "b", "post_key", "p",
                "access_token", "old"));
        assertThat(page.nextParams()).isNull();
        server.verify();
    }

    @Test
    void errorCodesBecomeMessages() {
        server.expect(requestTo(startsWith("https://openapi.band.us/v2/profile?")))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).contentType(MediaType.APPLICATION_JSON).body(
                        "{\"result_data\":{\"message\":\"oauth error\",\"detail\":{\"error\":\"invalid_token\"}},\"result_code\":300}"));
        assertThatThrownBy(() -> client.profile("bad", null)).isInstanceOf(BandApiException.class)
                .satisfies(e -> assertThat(((BandApiException) e).getCode()).isEqualTo(ErrorCode.BAND_TOKEN_INVALID));
    }

    @Test
    void plainUnauthorizedBody() {
        server.expect(requestTo(startsWith("https://openapi.band.us/v2.1/bands?")))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("unauthorized"));
        assertThatThrownBy(() -> client.bands("bad")).isInstanceOf(BandApiException.class)
                .satisfies(e -> assertThat(((BandApiException) e).isTokenProblem()).isTrue());
    }

    @Test
    void createCommentSendsQueryParams() {
        server.expect(requestTo(startsWith("https://openapi.band.us/v2/band/post/comment/create?")))
                .andExpect(method(HttpMethod.POST))
                .andExpect(queryParam("body", "%EA%BC%AD%EC%A7%80%EB%A7%98%EB%8B%98%20%ED%99%95%EC%9D%B8"))
                .andRespond(withSuccess("{\"result_code\":1,\"result_data\":{\"message\":\"success\"}}", MediaType.APPLICATION_JSON));
        client.createComment("tok", "b", "p", "꼭지맘님 확인");
        server.verify();
    }

    @Test
    void permissionsReadsBothNames() {
        server.expect(requestTo(startsWith("https://openapi.band.us/v2/band/permissions?")))
                .andRespond(withSuccess("{\"result_code\":1,\"result_data\":{\"permission\":[\"posting\",\"commenting\"]}}",
                        MediaType.APPLICATION_JSON));
        assertThat(client.permissions("tok", "b", java.util.Set.of("commenting"))).contains("commenting");
    }

    @Test
    void cooldownErrorIsMapped() {
        assertThat(BandApiException.of(1003, "Cool down time restriction").getCode()).isEqualTo(ErrorCode.BAND_COOLDOWN);
        assertThat(BandApiException.of(60204, "x").getCode()).isEqualTo(ErrorCode.BAND_NOT_ACCESSIBLE);
        assertThat(BandApiException.of(60204, "x").getMessage()).contains("60204");
    }
}
