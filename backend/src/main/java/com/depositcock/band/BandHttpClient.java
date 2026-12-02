package com.depositcock.band;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import com.depositcock.band.BandModels.Author;
import com.depositcock.band.BandModels.Band;
import com.depositcock.band.BandModels.Comment;
import com.depositcock.band.BandModels.Page;
import com.depositcock.band.BandModels.Post;
import com.depositcock.band.BandModels.Profile;
import com.depositcock.common.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * 밴드 Open API 호출 (https://openapi.band.us). 모든 호출은 BandCallGate 로 간격을 지킨다.
 * - 토큰은 쿼리 access_token 으로 보낸다 (가이드 표 전부, 9장 예제와 같음)
 * - POST(댓글 작성·삭제)도 값을 쿼리로 보낸다: 공개 예제 JS·Kotlin·TypeScript(band-pot)가 이렇게 보낸다 (Ruby 예제는 form body).
 *   어느 쪽이 맞는지 공식 가이드에는 없다 → 맥북에서 실제 호출로 확인 (10-1)
 * - 값은 URI 변수로 넣어 전부 인코딩한다 (토큰의 +·/·= 가 깨지지 않게)
 * - 주소에 토큰이 들어가므로 예외 메시지(주소 포함)를 로그·화면에 내보내지 않는다 (7장)
 */
@Component
@Slf4j
public class BandHttpClient implements BandApi {

    private static final Pattern PARAM_NAME = Pattern.compile("[A-Za-z0-9_]+");

    private final RestClient rest;
    private final BandCallGate gate;
    private final ObjectMapper mapper;
    private final ZoneId zone;

    /** 연결·응답 대기 시간은 application.yml 의 spring.http.client.* (스프링이 만든 RestClient.Builder 에 들어 있음) */
    public BandHttpClient(RestClient.Builder builder, AppProperties properties, BandCallGate gate, ObjectMapper mapper) {
        this.rest = builder.baseUrl(properties.band().baseUrl()).build();
        this.gate = gate;
        this.mapper = mapper;
        this.zone = ZoneId.of(properties.zone());
    }

    @Override
    public Profile profile(String token, String bandKey) {
        Map<String, String> params = params(token);
        if (bandKey != null) {
            params.put("band_key", bandKey);
        }
        JsonNode data = call(HttpMethod.GET, "/v2/profile", params);
        return new Profile(text(data, "user_key"), text(data, "name"), text(data, "profile_image_url"));
    }

    @Override
    public List<Band> bands(String token) {
        JsonNode data = call(HttpMethod.GET, "/v2.1/bands", params(token));
        List<Band> bands = new ArrayList<>();
        for (JsonNode b : data.path("bands")) {
            bands.add(new Band(text(b, "band_key"), text(b, "name"), text(b, "cover"),
                    b.hasNonNull("member_count") ? b.path("member_count").asInt() : null));
        }
        return bands;
    }

    @Override
    public Page<Post> posts(String token, String bandKey, Map<String, String> nextParams) {
        Map<String, String> params = nextParams == null ? params(token) : withToken(nextParams, token);
        params.putIfAbsent("band_key", bandKey);
        params.put("locale", "ko_KR");
        JsonNode data = call(HttpMethod.GET, "/v2/band/posts", params);
        List<Post> posts = new ArrayList<>();
        for (JsonNode p : data.path("items")) {
            posts.add(post(p, bandKey));
        }
        return new Page<>(posts, nextParams(data));
    }

    @Override
    public Post post(String token, String bandKey, String postKey) {
        Map<String, String> params = params(token);
        params.put("band_key", bandKey);
        params.put("post_key", postKey);
        JsonNode data = call(HttpMethod.GET, "/v2.1/band/post", params);
        return post(data.path("post"), bandKey);
    }

    @Override
    public Page<Comment> comments(String token, String bandKey, String postKey, Map<String, String> nextParams) {
        Map<String, String> params = nextParams == null ? params(token) : withToken(nextParams, token);
        params.putIfAbsent("band_key", bandKey);
        params.putIfAbsent("post_key", postKey);
        params.putIfAbsent("sort", "+created_at");
        JsonNode data = call(HttpMethod.GET, "/v2/band/post/comments", params);
        List<Comment> comments = new ArrayList<>();
        for (JsonNode c : data.path("items")) {
            String content = c.hasNonNull("content") ? c.path("content").asText() : text(c, "body");
            comments.add(new Comment(text(c, "comment_key"), content == null ? "" : content, author(c.path("author")),
                    time(c.path("created_at"))));
        }
        return new Page<>(comments, nextParams(data));
    }

    @Override
    public void createComment(String token, String bandKey, String postKey, String body) {
        Map<String, String> params = params(token);
        params.put("band_key", bandKey);
        params.put("post_key", postKey);
        params.put("body", body);
        call(HttpMethod.POST, "/v2/band/post/comment/create", params);
    }

    @Override
    public void removeComment(String token, String bandKey, String postKey, String commentKey) {
        Map<String, String> params = params(token);
        params.put("band_key", bandKey);
        params.put("post_key", postKey);
        params.put("comment_key", commentKey);
        call(HttpMethod.POST, "/v2/band/post/comment/remove", params);
    }

    @Override
    public Set<String> permissions(String token, String bandKey, Set<String> wanted) {
        Map<String, String> params = params(token);
        params.put("band_key", bandKey);
        params.put("permissions", String.join(",", wanted));
        JsonNode data = call(HttpMethod.GET, "/v2/band/permissions", params);
        // 가이드 표는 permissions, 응답 예시는 permission (8-8) → 둘 다 읽는다
        JsonNode list = data.has("permissions") ? data.path("permissions") : data.path("permission");
        Set<String> granted = new HashSet<>();
        list.forEach(n -> granted.add(n.asText()));
        return granted;
    }

    // ---------- 내부 ----------

    private JsonNode call(HttpMethod method, String path, Map<String, String> params) {
        try {
            return gate.call(() -> exchange(method, path, params));
        } catch (BandApiException e) {
            if (!e.isCooldown()) {
                throw e;
            }
            // 쿨타임(1003): 더 쉬었다가 한 번만 다시
            gate.coolDown();
            return gate.call(() -> exchange(method, path, params));
        }
    }

    private JsonNode exchange(HttpMethod method, String path, Map<String, String> params) {
        StringBuilder template = new StringBuilder(path);
        Map<String, Object> variables = new LinkedHashMap<>();
        int i = 0;
        for (Map.Entry<String, String> e : params.entrySet()) {
            if (e.getValue() == null || !PARAM_NAME.matcher(e.getKey()).matches()) {
                continue;
            }
            template.append(i == 0 ? '?' : '&').append(e.getKey()).append("={v").append(i).append('}');
            variables.put("v" + i, e.getValue());
            i++;
        }
        try {
            return rest.method(method).uri(template.toString(), variables)
                    .exchange((request, response) -> parse(response.getStatusCode().value(), response.getBody().readAllBytes()),
                            true);
        } catch (BandApiException e) {
            throw e;
        } catch (RuntimeException e) {
            // 예외 메시지에 토큰이 든 주소가 들어 있으므로 종류만 남긴다
            log.warn("밴드 API 연결 실패: {} {}", path, e.getClass().getSimpleName());
            throw BandApiException.of(BandApiException.UNREACHABLE, e.getClass().getSimpleName());
        }
    }

    private JsonNode parse(int httpStatus, byte[] body) {
        JsonNode root;
        try {
            root = mapper.readTree(body);
        } catch (IOException e) {
            root = null;
        }
        if (root == null || !root.isObject() || !root.has("result_code")) {
            // v1 때 토큰 없이 부르면 본문 "unauthorized" (9장)
            if (httpStatus == 401) {
                throw BandApiException.of(10401, "unauthorized");
            }
            log.warn("밴드 API 응답을 읽지 못함: HTTP {}", httpStatus);
            throw BandApiException.of(BandApiException.UNREADABLE, "HTTP " + httpStatus);
        }
        int code = root.path("result_code").asInt(BandApiException.UNREADABLE);
        JsonNode data = root.path("result_data");
        if (code != 1) {
            String message = data.hasNonNull("message") ? data.path("message").asText()
                    : root.hasNonNull("message") ? root.path("message").asText() : "";
            log.warn("밴드 API 실패: result_code {} {}", code, message);
            throw BandApiException.of(code, message);
        }
        return data;
    }

    private Post post(JsonNode p, String bandKey) {
        String postBandKey = text(p, "band_key");
        return new Post(text(p, "post_key"), postBandKey == null ? bandKey : postBandKey, text(p, "content"),
                author(p.path("author")), p.hasNonNull("comment_count") ? p.path("comment_count").asInt() : null,
                time(p.path("created_at")));
    }

    private static Author author(JsonNode a) {
        String name = text(a, "name");
        return new Author(text(a, "user_key"), name == null ? "" : name.trim(), text(a, "description"), text(a, "role"));
    }

    /** next_params 를 문자열 지도로. 없거나 비었으면 null (마지막 페이지) */
    private static Map<String, String> nextParams(JsonNode data) {
        JsonNode next = data.path("paging").path("next_params");
        if (!next.isObject() || next.isEmpty()) {
            return null;
        }
        Map<String, String> params = new LinkedHashMap<>();
        next.fields().forEachRemaining(e -> {
            if (!e.getValue().isNull()) {
                params.put(e.getKey(), e.getValue().asText());
            }
        });
        return params.isEmpty() ? null : params;
    }

    private LocalDateTime time(JsonNode epochMillis) {
        if (epochMillis == null || !epochMillis.canConvertToLong()) {
            return null;
        }
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis.asLong()), zone);
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }

    private static Map<String, String> params(String token) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("access_token", token);
        return params;
    }

    /** 다음 페이지: 밴드가 준 next_params 그대로 + 지금 토큰 (next_params 안의 토큰과 같음) */
    private static Map<String, String> withToken(Map<String, String> nextParams, String token) {
        Map<String, String> params = new LinkedHashMap<>(nextParams);
        params.put("access_token", token);
        return params;
    }
}
